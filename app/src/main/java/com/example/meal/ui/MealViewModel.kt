package com.example.meal.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.preferences.OfflineGeneratorSettings
import com.example.data.preferences.UserPreferencesRepository
import com.example.meal.data.model.AiConfigurationEntity
import com.example.meal.data.model.CurryFishMappingEntity
import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodRecipeIngredient
import com.example.meal.data.model.GroceryListEntity
import com.example.meal.data.model.GroceryListItemEntity
import com.example.meal.data.model.IngredientEntity
import com.example.meal.data.model.MealPlanDayEntity
import com.example.meal.data.model.MealPlanEntity
import com.example.meal.data.model.MealPlanSource
import com.example.meal.data.remote.GeminiCallResult
import com.example.meal.data.remote.GeminiClient
import com.example.meal.data.remote.GeminiModelOption
import com.example.meal.data.repository.BazarTransferSummary
import com.example.meal.data.repository.MealGenerationOutcome
import com.example.meal.data.repository.MealRepository
import com.example.meal.data.repository.PendingMealPlanReview
import com.example.meal.data.repository.SingleDaySavedRegenerateOutcome
import com.example.meal.data.security.ApiKeyCryptoHelper
import com.example.meal.domain.BazarTransferPlan
import com.example.meal.domain.MealCalendarHelper
import com.example.meal.domain.MissingIngredientDish
import com.example.meal.domain.offline.OfflineDayPlan
import com.example.meal.domain.offline.OfflineGenerationOutcome
import com.example.meal.domain.offline.OfflineMealPlanSettings
import com.example.meal.domain.offline.OfflinePlanType
import com.example.meal.domain.offline.OfflineValidationReport
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

data class AiConfigUiState(
    val apiKeyInput: String = "",
    val selectedModel: String = "gemini-2.5-flash",
    val availableModels: List<GeminiModelOption> = GeminiClient.DEFAULT_SUPPORTED_MODELS,
    val isTestingConnection: Boolean = false,
    val isLoadingModels: Boolean = false,
    val statusMessage: String = ""
)

data class MealGenerationUiState(
    val isGenerating: Boolean = false,
    val regeneratingDate: String? = null,
    val progressMessage: String = "",
    val errorMessage: String? = null,
    val rawResponsePreview: String? = null,
    val validationErrors: List<String> = emptyList(),
    val lastSuccessMessage: String? = null,
    val pendingReview: PendingMealPlanReview? = null,
    val dayFeedbackDate: String? = null,
    val dayFeedbackMessage: String? = null,
    val dayFeedbackIsError: Boolean = false,
    val dayFeedbackRawResponse: String? = null
)

data class GroceryUiState(
    val selectedWeekNumber: Int = 1, // 0 = full month, 1..5 = week
    val servings: Int = 4,
    val isRefreshing: Boolean = false,
    val missingDishes: List<MissingIngredientDish> = emptyList(),
    val transferPreview: BazarTransferPlan? = null,
    val transferMessage: String? = null
)

data class OfflinePlannerUiState(
    val isGenerating: Boolean = false,
    val plan: List<OfflineDayPlan> = emptyList(),
    val report: OfflineValidationReport? = null,
    val warnings: List<String> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val selectedWeekIndex: Int = 1,
    val savedMessage: String? = null,
    val isSavingToMonth: Boolean = false,
    val isSavedToMonthlyPlan: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class MealViewModel @JvmOverloads constructor(
    application: Application,
    customDb: AppDatabase? = null,
    customGeminiClient: GeminiClient = GeminiClient()
) : AndroidViewModel(application) {

    private val db = customDb ?: AppDatabase.getDatabase(application)
    private val cryptoHelper = ApiKeyCryptoHelper(application)
    val repository = MealRepository(db, cryptoHelper, customGeminiClient)
    private val prefs = UserPreferencesRepository(application)

    private val _selectedMonth = MutableStateFlow(Calendar.getInstance().get(Calendar.MONTH) + 1)
    val selectedMonth: StateFlow<Int> = _selectedMonth.asStateFlow()

    private val _selectedYear = MutableStateFlow(Calendar.getInstance().get(Calendar.YEAR))
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val _aiUiState = MutableStateFlow(AiConfigUiState())
    val aiUiState: StateFlow<AiConfigUiState> = _aiUiState.asStateFlow()

    private val _generationState = MutableStateFlow(MealGenerationUiState())
    val generationState: StateFlow<MealGenerationUiState> = _generationState.asStateFlow()

    private val _groceryUiState = MutableStateFlow(GroceryUiState())
    val groceryUiState: StateFlow<GroceryUiState> = _groceryUiState.asStateFlow()

    private val _offlineState = MutableStateFlow(OfflinePlannerUiState())
    val offlineState: StateFlow<OfflinePlannerUiState> = _offlineState.asStateFlow()

    private val _navigateToMealListEvents = MutableSharedFlow<MealListTab>(extraBufferCapacity = 8)
    val navigateToMealListEvents: SharedFlow<MealListTab> = _navigateToMealListEvents.asSharedFlow()

    private var offlineGenerationJob: Job? = null
    private var offlineStatusDismissJob: Job? = null
    private var offlineSavedDismissJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            val savedKey = repository.loadDecryptedApiKey()
            val savedConfig = repository.getAiConfig().firstOrNull()
            _aiUiState.value = _aiUiState.value.copy(
                apiKeyInput = savedKey,
                selectedModel = savedConfig?.selectedModel ?: _aiUiState.value.selectedModel
            )
            repository.loadCachedOfflinePlan()?.let { cached ->
                val defaultWeek = MealCalendarHelper.defaultWeekForDates(cached.plan.map { it.date })
                val firstParts = cached.plan.firstOrNull()?.date?.split("-")
                val alreadySaved = if (firstParts?.size == 3) {
                    val y = firstParts[0].toIntOrNull()
                    val m = firstParts[1].toIntOrNull()
                    if (y != null && m != null) {
                        repository.getExistingPlanSync(m, y)?.source == MealPlanSource.OFFLINE
                    } else false
                } else false
                _offlineState.value = OfflinePlannerUiState(
                    plan = cached.plan,
                    report = cached.report,
                    warnings = cached.warnings,
                    selectedWeekIndex = defaultWeek,
                    isSavedToMonthlyPlan = alreadySaved
                )
                setOfflineStatusMessage("আগের অফলাইন প্ল্যান লোড করা হয়েছে (${cached.plan.size} দিন)।")
            }
        }
    }

    val allFoodCategories: StateFlow<List<FoodCategoryEntity>> = repository.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFoodItems: StateFlow<List<FoodItemEntity>> = repository.getAllFoodItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allIngredients: StateFlow<List<IngredientEntity>> = repository.getAllIngredients()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRecipeIngredients: StateFlow<List<FoodRecipeIngredient>> = repository.getAllRecipeIngredients()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMealPlans: StateFlow<List<MealPlanEntity>> = repository.getAllMealPlans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiConfig: StateFlow<AiConfigurationEntity?> = repository.getAiConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val curryFishMappings: StateFlow<Map<Long, Set<Long>>> = repository.getAllCurryFishMappings()
        .map { rows ->
            rows.associate { row ->
                row.curryFoodId to com.example.meal.domain.MealJsonCodec.decodeIdList(row.allowedFishIdsJson).toSet()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val offlineSettings: StateFlow<OfflineGeneratorSettings> = prefs.offlineGeneratorSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OfflineGeneratorSettings())

    val selectedMonthPlan: StateFlow<MealPlanEntity?> = _selectedMonth
        .flatMapLatest { m ->
            _selectedYear.flatMapLatest { y ->
                repository.getMealPlanForMonth(m, y)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedPlanDays: StateFlow<List<MealPlanDayEntity>> = selectedMonthPlan
        .flatMapLatest { plan ->
            if (plan == null) flowOf(emptyList()) else repository.getDaysForPlan(plan.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedPlanGroceryLists: StateFlow<List<GroceryListEntity>> = selectedMonthPlan
        .flatMapLatest { plan ->
            if (plan == null) flowOf(emptyList()) else repository.getGroceryListsForPlan(plan.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeGroceryList: StateFlow<GroceryListEntity?> = selectedPlanGroceryLists
        .flatMapLatest { lists ->
            _groceryUiState.flatMapLatest { ui ->
                flowOf(lists.find { it.weekNumber == ui.selectedWeekNumber })
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeGroceryItems: StateFlow<List<GroceryListItemEntity>> = activeGroceryList
        .flatMapLatest { list ->
            if (list == null) flowOf(emptyList()) else repository.getGroceryItemsForList(list.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Month & Year ---
    fun setMonthYear(month: Int, year: Int) {
        _selectedMonth.value = month
        _selectedYear.value = year
        _generationState.value = MealGenerationUiState()
    }

    // --- Food & Category CRUD ---
    fun addCategory(name: String, description: String, mealSlot: String) {
        viewModelScope.launch {
            repository.addCategory(name, description, mealSlot, "CUSTOM")
        }
    }

    fun renameCategory(category: FoodCategoryEntity, newName: String, newDesc: String) {
        viewModelScope.launch {
            repository.updateCategory(category.copy(name = newName.trim(), description = newDesc.trim()))
        }
    }

    fun deleteCategory(category: FoodCategoryEntity, force: Boolean = false, onHasItems: () -> Unit = {}) {
        viewModelScope.launch {
            if (force) {
                repository.deleteCategoryForce(category)
            } else {
                val deleted = repository.deleteCategory(category)
                if (!deleted) onHasItems()
            }
        }
    }

    fun addFoodItem(item: FoodItemEntity) {
        viewModelScope.launch { repository.addFoodItem(item) }
    }

    fun updateFoodItem(item: FoodItemEntity) {
        viewModelScope.launch { repository.updateFoodItem(item) }
    }

    fun deleteFoodItem(item: FoodItemEntity) {
        viewModelScope.launch { repository.deleteFoodItem(item) }
    }

    fun toggleFoodActive(item: FoodItemEntity) {
        viewModelScope.launch { repository.toggleFoodActive(item) }
    }

    fun setAllFoodsActive(isActive: Boolean) {
        viewModelScope.launch { repository.setAllFoodsActive(isActive) }
    }

    fun updateCurryFishMapping(curryFoodId: Long, allowedFishIds: Set<Long>) {
        viewModelScope.launch { repository.updateCurryFishMapping(curryFoodId, allowedFishIds) }
    }

    // --- Offline Meal Planner ---
    fun updateOfflineSettings(settings: OfflineGeneratorSettings) {
        viewModelScope.launch {
            prefs.saveOfflineGeneratorSettings(settings)
        }
    }

    fun selectOfflineWeek(weekIndex: Int) {
        _offlineState.value = _offlineState.value.copy(selectedWeekIndex = weekIndex)
    }

    private fun setOfflineStatusMessage(message: String?, autoHide: Boolean = true) {
        offlineStatusDismissJob?.cancel()
        _offlineState.value = _offlineState.value.copy(statusMessage = message)
        if (autoHide && !message.isNullOrBlank()) {
            offlineStatusDismissJob = viewModelScope.launch {
                delay(3_000L)
                val cur = _offlineState.value
                if (!cur.isGenerating && cur.statusMessage == message) {
                    _offlineState.value = cur.copy(statusMessage = null)
                }
            }
        }
    }

    private fun setOfflineSavedMessage(message: String?) {
        offlineSavedDismissJob?.cancel()
        _offlineState.value = _offlineState.value.copy(savedMessage = message)
        if (!message.isNullOrBlank()) {
            offlineSavedDismissJob = viewModelScope.launch {
                delay(3_000L)
                val cur = _offlineState.value
                if (cur.savedMessage == message) {
                    _offlineState.value = cur.copy(savedMessage = null)
                }
            }
        }
    }

    fun generateOfflineMealPlan(overrideSettings: OfflineGeneratorSettings? = null) {
        val current = overrideSettings ?: offlineSettings.value
        offlineGenerationJob?.cancel()
        offlineStatusDismissJob?.cancel()
        offlineSavedDismissJob?.cancel()
        offlineGenerationJob = viewModelScope.launch {
            if (overrideSettings != null) {
                prefs.saveOfflineGeneratorSettings(overrideSettings)
            }
            _offlineState.value = _offlineState.value.copy(
                isGenerating = true,
                errorMessage = null,
                statusMessage = "অফলাইন নিয়ম অনুযায়ী মিল প্ল্যান তৈরি হচ্ছে...",
                savedMessage = null,
                isSavingToMonth = false,
                isSavedToMonthlyPlan = false
            )
            val planType = runCatching { OfflinePlanType.valueOf(current.planType) }
                .getOrDefault(OfflinePlanType.MONTH)
            val domainSettings = OfflineMealPlanSettings(
                planType = planType,
                monthKey = current.monthKey,
                weekStartDate = current.weekStartDate,
                customStartDate = current.customStartDate,
                customDays = current.customDays,
                dalMin = current.dalMin,
                saladProb = current.saladProb,
                maxAttempts = current.maxAttempts
            )
            when (val outcome = repository.generateOfflinePlan(domainSettings) { isActive }) {
                is OfflineGenerationOutcome.Success -> {
                    val defaultWeek = MealCalendarHelper.defaultWeekForDates(outcome.plan.map { it.date })
                    _offlineState.value = OfflinePlannerUiState(
                        isGenerating = false,
                        plan = outcome.plan,
                        report = outcome.report,
                        warnings = outcome.warnings,
                        selectedWeekIndex = defaultWeek,
                        isSavedToMonthlyPlan = false
                    )
                    setOfflineStatusMessage(
                        "Valid Plan তৈরি হয়েছে! ${outcome.plan.size} দিন · ${outcome.attempts} attempt · ${outcome.nodes} ধাপ পরীক্ষা।"
                    )
                    if (outcome.report.isValid) {
                        _navigateToMealListEvents.tryEmit(MealListTab.OFFLINE)
                    }
                }
                is OfflineGenerationOutcome.Failure -> {
                    _offlineState.value = _offlineState.value.copy(
                        isGenerating = false,
                        plan = emptyList(),
                        report = null,
                        warnings = emptyList(),
                        statusMessage = null,
                        errorMessage = outcome.message,
                        isSavedToMonthlyPlan = false
                    )
                }
            }
        }
    }

    fun cancelOfflineGeneration() {
        val wasGenerating = _offlineState.value.isGenerating
        offlineGenerationJob?.cancel()
        offlineGenerationJob = null
        if (wasGenerating) {
            _offlineState.value = _offlineState.value.copy(isGenerating = false)
            setOfflineStatusMessage("তৈরি করা বাতিল করা হয়েছে।")
        }
    }

    fun revalidateOfflinePlan() {
        val plan = _offlineState.value.plan
        if (plan.isEmpty()) return
        val dalMin = offlineSettings.value.dalMin
        viewModelScope.launch {
            val report = repository.revalidateOfflinePlan(plan, dalMin)
            _offlineState.value = _offlineState.value.copy(report = report)
        }
    }

    fun resetOfflinePlan() {
        offlineGenerationJob?.cancel()
        offlineStatusDismissJob?.cancel()
        offlineSavedDismissJob?.cancel()
        viewModelScope.launch {
            repository.clearOfflinePlanCache()
            _offlineState.value = OfflinePlannerUiState()
            setOfflineStatusMessage("অফলাইন প্ল্যান রিসেট হয়েছে। নতুন প্ল্যান তৈরি করুন।")
        }
    }

    fun saveOfflinePlanToMonthlyDb(onSavedMonth: (Int, Int) -> Unit = { _, _ -> }) {
        val plan = _offlineState.value.plan
        if (plan.isEmpty() || _offlineState.value.isSavingToMonth) return
        viewModelScope.launch {
            _offlineState.value = _offlineState.value.copy(isSavingToMonth = true)
            val savedMonthYear = repository.saveOfflinePlanToMonth(plan)
            if (savedMonthYear != null) {
                val (m, y) = savedMonthYear
                _selectedMonth.value = m
                _selectedYear.value = y
                _offlineState.value = _offlineState.value.copy(
                    isSavingToMonth = false,
                    isSavedToMonthlyPlan = true
                )
                setOfflineSavedMessage(
                    "${plan.size} দিনের অফলাইন প্ল্যান মাসের প্ল্যানে সংরক্ষিত হয়েছে (এখন গ্রোসারি ফর্দ তৈরি করতে পারবেন)।"
                )
                refreshGroceryList(weekNumber = _groceryUiState.value.selectedWeekNumber)
                onSavedMonth(m, y)
            } else {
                _offlineState.value = _offlineState.value.copy(isSavingToMonth = false)
            }
        }
    }

    fun addIngredientToFood(foodId: Long, name: String, category: String, qty: Double, unit: String) {
        viewModelScope.launch { repository.addIngredientToFood(foodId, name, category, qty, unit) }
    }

    fun updateFoodIngredient(relationId: Long, foodId: Long, ingredientId: Long, qty: Double, unit: String) {
        viewModelScope.launch { repository.updateFoodIngredient(relationId, foodId, ingredientId, qty, unit) }
    }

    fun deleteFoodIngredient(relationId: Long) {
        viewModelScope.launch { repository.deleteFoodIngredient(relationId) }
    }

    fun addMasterIngredient(name: String, category: String, defaultUnit: String) {
        viewModelScope.launch { repository.addMasterIngredient(name, category, defaultUnit) }
    }

    fun updateMasterIngredient(ingredient: IngredientEntity) {
        viewModelScope.launch { repository.updateMasterIngredient(ingredient) }
    }

    fun deleteMasterIngredient(ingredient: IngredientEntity) {
        viewModelScope.launch { repository.deleteMasterIngredient(ingredient) }
    }

    // --- AI Configuration ---
    fun syncAiKeyFromStorage() {
        viewModelScope.launch {
            val key = repository.loadDecryptedApiKey()
            val cfg = aiConfig.value
            _aiUiState.value = _aiUiState.value.copy(
                apiKeyInput = key,
                selectedModel = cfg?.selectedModel ?: _aiUiState.value.selectedModel
            )
        }
    }

    fun onApiKeyChanged(newKey: String) {
        val currentModel = _aiUiState.value.selectedModel
        _aiUiState.value = _aiUiState.value.copy(apiKeyInput = newKey, statusMessage = "")
        viewModelScope.launch {
            repository.invalidateAiVerification(currentModel)
        }
    }

    fun onModelSelected(newModel: String) {
        _aiUiState.value = _aiUiState.value.copy(selectedModel = newModel, statusMessage = "")
        viewModelScope.launch {
            repository.invalidateAiVerification(newModel)
        }
    }

    fun fetchAvailableModels() {
        val key = _aiUiState.value.apiKeyInput
        viewModelScope.launch {
            _aiUiState.value = _aiUiState.value.copy(isLoadingModels = true, statusMessage = "")
            when (val res = repository.fetchModels(key)) {
                is GeminiCallResult.Success -> {
                    val models = res.data
                    val currentSelected = _aiUiState.value.selectedModel
                    val resolvedSelected = if (models.any { it.id == currentSelected }) {
                        currentSelected
                    } else {
                        models.firstOrNull()?.id ?: currentSelected
                    }
                    _aiUiState.value = _aiUiState.value.copy(
                        availableModels = models,
                        selectedModel = resolvedSelected,
                        isLoadingModels = false,
                        statusMessage = "${models.size}টি Gemini মডেল পাওয়া গেছে।"
                    )
                }
                is GeminiCallResult.Failure -> {
                    _aiUiState.value = _aiUiState.value.copy(
                        isLoadingModels = false,
                        statusMessage = res.userMessage
                    )
                }
            }
        }
    }

    fun testAiConnection() {
        val state = _aiUiState.value
        viewModelScope.launch {
            _aiUiState.value = state.copy(isTestingConnection = true, statusMessage = "")
            when (val res = repository.testConnection(state.apiKeyInput, state.selectedModel)) {
                is GeminiCallResult.Success -> {
                    _aiUiState.value = _aiUiState.value.copy(
                        isTestingConnection = false,
                        statusMessage = res.data
                    )
                }
                is GeminiCallResult.Failure -> {
                    _aiUiState.value = _aiUiState.value.copy(
                        isTestingConnection = false,
                        statusMessage = res.userMessage
                    )
                }
            }
        }
    }

    fun saveAiConfiguration() {
        val state = _aiUiState.value
        viewModelScope.launch {
            repository.saveAiConfig(state.apiKeyInput, state.selectedModel)
            _aiUiState.value = _aiUiState.value.copy(
                statusMessage = "কনফিগারেশন সংরক্ষিত হয়েছে।"
            )
        }
    }

    // --- Meal Plan Generation ---
    fun generateMonthlyPlan(preserveLocked: Boolean = true) {
        val m = _selectedMonth.value
        val y = _selectedYear.value
        viewModelScope.launch {
            _generationState.value = MealGenerationUiState(
                isGenerating = true,
                progressMessage = "শুরু হচ্ছে..."
            )
            when (val outcome = repository.generateMonthlyPlan(m, y, preserveLocked) { msg ->
                _generationState.value = _generationState.value.copy(progressMessage = msg)
            }) {
                is MealGenerationOutcome.ReadyForReview -> {
                    if (outcome.review.validationResult.isValid) {
                        repository.saveReviewedPlan(outcome.review)
                        refreshGroceryList(weekNumber = _groceryUiState.value.selectedWeekNumber)
                        _generationState.value = MealGenerationUiState(
                            isGenerating = false,
                            lastSuccessMessage = "${outcome.review.days.size} দিনের মিল প্ল্যান সব নিয়ম মেনে তৈরি ও সংরক্ষিত হয়েছে!"
                        )
                        _navigateToMealListEvents.tryEmit(MealListTab.SAVED_MONTHLY)
                    } else {
                        _generationState.value = MealGenerationUiState(
                            isGenerating = false,
                            pendingReview = outcome.review
                        )
                    }
                }
                is MealGenerationOutcome.ApiError -> {
                    _generationState.value = MealGenerationUiState(
                        isGenerating = false,
                        errorMessage = outcome.message,
                        rawResponsePreview = outcome.rawResponsePreview
                    )
                }
            }
        }
    }

    fun regenerateWeek(weekNumber: Int) {
        val plan = selectedMonthPlan.value ?: return
        viewModelScope.launch {
            _generationState.value = MealGenerationUiState(
                isGenerating = true,
                progressMessage = "সপ্তাহ $weekNumber তৈরি হচ্ছে..."
            )
            when (val outcome = repository.regenerateWeek(plan.id, weekNumber) { msg ->
                _generationState.value = _generationState.value.copy(progressMessage = msg)
            }) {
                is MealGenerationOutcome.ReadyForReview -> {
                    if (outcome.review.validationResult.isValid) {
                        repository.saveReviewedPlan(outcome.review)
                        refreshGroceryList(weekNumber = _groceryUiState.value.selectedWeekNumber)
                        _generationState.value = MealGenerationUiState(
                            isGenerating = false,
                            lastSuccessMessage = "সপ্তাহ $weekNumber নিয়ম অনুযায়ী তৈরি ও সংরক্ষিত হয়েছে!"
                        )
                        _navigateToMealListEvents.tryEmit(MealListTab.SAVED_MONTHLY)
                    } else {
                        _generationState.value = MealGenerationUiState(
                            isGenerating = false,
                            pendingReview = outcome.review
                        )
                    }
                }
                is MealGenerationOutcome.ApiError -> {
                    _generationState.value = MealGenerationUiState(
                        isGenerating = false,
                        errorMessage = outcome.message,
                        rawResponsePreview = outcome.rawResponsePreview
                    )
                }
            }
        }
    }

    fun retryFixPendingPlan() {
        val currentReview = _generationState.value.pendingReview ?: return
        viewModelScope.launch {
            _generationState.value = _generationState.value.copy(
                isGenerating = true,
                errorMessage = null,
                progressMessage = "ভঙ্গ হওয়া নিয়মগুলো AI দিয়ে ঠিক করা হচ্ছে..."
            )
            when (val outcome = repository.repairPendingPlanWithAi(currentReview) { msg ->
                _generationState.value = _generationState.value.copy(progressMessage = msg)
            }) {
                is MealGenerationOutcome.ReadyForReview -> {
                    if (outcome.review.validationResult.isValid) {
                        repository.saveReviewedPlan(outcome.review)
                        refreshGroceryList(weekNumber = _groceryUiState.value.selectedWeekNumber)
                        _generationState.value = MealGenerationUiState(
                            isGenerating = false,
                            lastSuccessMessage = "সব নিয়ম ঠিক করে ${outcome.review.days.size} দিনের মিল প্ল্যান সংরক্ষিত হয়েছে!"
                        )
                        _navigateToMealListEvents.tryEmit(MealListTab.SAVED_MONTHLY)
                    } else {
                        _generationState.value = MealGenerationUiState(
                            isGenerating = false,
                            pendingReview = outcome.review
                        )
                    }
                }
                is MealGenerationOutcome.ApiError -> {
                    _generationState.value = _generationState.value.copy(
                        isGenerating = false,
                        errorMessage = outcome.message,
                        rawResponsePreview = outcome.rawResponsePreview
                    )
                }
            }
        }
    }

    fun regeneratePendingDay(targetDate: String) {
        val currentReview = _generationState.value.pendingReview ?: return
        viewModelScope.launch {
            _generationState.value = _generationState.value.copy(
                isGenerating = true,
                regeneratingDate = targetDate,
                errorMessage = null,
                rawResponsePreview = null,
                lastSuccessMessage = null,
                dayFeedbackDate = null,
                dayFeedbackMessage = null,
                dayFeedbackIsError = false,
                dayFeedbackRawResponse = null,
                progressMessage = "$targetDate-এর খাবার পুনরায় তৈরি হচ্ছে..."
            )
            when (val outcome = repository.regenerateSingleDayInReview(currentReview, targetDate) { msg ->
                _generationState.value = _generationState.value.copy(progressMessage = msg)
            }) {
                is MealGenerationOutcome.ReadyForReview -> {
                    if (outcome.review.validationResult.isValid) {
                        repository.saveReviewedPlan(outcome.review)
                        refreshGroceryList(weekNumber = _groceryUiState.value.selectedWeekNumber)
                        _generationState.value = MealGenerationUiState(
                            isGenerating = false,
                            lastSuccessMessage = "$targetDate সহ পুরো মিল প্ল্যান সব নিয়ম মেনে সংরক্ষিত হয়েছে!"
                        )
                        _navigateToMealListEvents.tryEmit(MealListTab.SAVED_MONTHLY)
                    } else {
                        val dayStillBroken = outcome.review.validationResult.dayErrors[targetDate].orEmpty().isNotEmpty()
                        val changed = outcome.review.lastSingleDayItemsChanged
                        val feedbackMsg = when {
                            !changed -> "AI আগের মতোই একই খাবার ফেরত দিয়েছে (কোনো পরিবর্তন হয়নি)। আবার চেষ্টা করুন বা ম্যানুয়ালি পরিবর্তন করুন।"
                            dayStillBroken -> "AI খাবার পরিবর্তন করেছে, তবে এখনো নিয়ম ভঙ্গ আছে। আবার রিজেনারেট করুন।"
                            else -> "$targetDate-এর খাবার নিয়ম অনুযায়ী সংশোধন হয়েছে!"
                        }
                        val isFeedbackErr = !changed || dayStillBroken
                        _generationState.value = MealGenerationUiState(
                            isGenerating = false,
                            regeneratingDate = null,
                            pendingReview = outcome.review,
                            errorMessage = if (!changed) "$targetDate: $feedbackMsg" else null,
                            rawResponsePreview = if (isFeedbackErr) outcome.review.lastSingleDayRawJson else null,
                            lastSuccessMessage = if (!isFeedbackErr) feedbackMsg else null,
                            dayFeedbackDate = targetDate,
                            dayFeedbackMessage = feedbackMsg,
                            dayFeedbackIsError = isFeedbackErr,
                            dayFeedbackRawResponse = if (isFeedbackErr) outcome.review.lastSingleDayRawJson else null
                        )
                    }
                }
                is MealGenerationOutcome.ApiError -> {
                    val apiMsg = "API ত্রুটি: ${outcome.message}"
                    _generationState.value = _generationState.value.copy(
                        isGenerating = false,
                        regeneratingDate = null,
                        errorMessage = "$targetDate • $apiMsg",
                        rawResponsePreview = outcome.rawResponsePreview,
                        dayFeedbackDate = targetDate,
                        dayFeedbackMessage = apiMsg,
                        dayFeedbackIsError = true,
                        dayFeedbackRawResponse = outcome.rawResponsePreview
                    )
                }
            }
        }
    }

    fun regenerateSavedDay(targetDate: String) {
        val plan = selectedMonthPlan.value ?: return
        viewModelScope.launch {
            _generationState.value = _generationState.value.copy(
                isGenerating = true,
                regeneratingDate = targetDate,
                errorMessage = null,
                rawResponsePreview = null,
                lastSuccessMessage = null,
                dayFeedbackDate = null,
                dayFeedbackMessage = null,
                dayFeedbackIsError = false,
                dayFeedbackRawResponse = null,
                progressMessage = "$targetDate-এর খাবার পুনরায় তৈরি হচ্ছে..."
            )
            when (val outcome = repository.regenerateSingleDayInSavedPlan(plan.id, targetDate) { msg ->
                _generationState.value = _generationState.value.copy(progressMessage = msg)
            }) {
                is SingleDaySavedRegenerateOutcome.Updated -> {
                    val remaining = outcome.validationResult.dayErrors[targetDate].orEmpty()
                    val changed = outcome.itemsChanged
                    val feedbackMsg = when {
                        !changed -> "AI আগের মতোই একই খাবার ফেরত দিয়েছে (কোনো পরিবর্তন হয়নি)। আবার চেষ্টা করুন বা সম্পাদনা করুন।"
                        remaining.isNotEmpty() -> "AI খাবার পরিবর্তন করেছে, তবে এখনো নিয়ম ভঙ্গ আছে।"
                        else -> "$targetDate-এর খাবার সফলভাবে পুনরায় তৈরি হয়েছে!"
                    }
                    val isErr = !changed || remaining.isNotEmpty()
                    _generationState.value = MealGenerationUiState(
                        isGenerating = false,
                        regeneratingDate = null,
                        errorMessage = if (isErr) "$targetDate: $feedbackMsg" else null,
                        validationErrors = remaining,
                        rawResponsePreview = if (isErr) outcome.rawResponsePreview else null,
                        lastSuccessMessage = if (!isErr) feedbackMsg else null,
                        dayFeedbackDate = targetDate,
                        dayFeedbackMessage = feedbackMsg,
                        dayFeedbackIsError = isErr,
                        dayFeedbackRawResponse = if (isErr) outcome.rawResponsePreview else null
                    )
                    if (changed) {
                        refreshGroceryList(weekNumber = _groceryUiState.value.selectedWeekNumber)
                    }
                }
                is SingleDaySavedRegenerateOutcome.ApiError -> {
                    val apiMsg = "API ত্রুটি: ${outcome.message}"
                    _generationState.value = _generationState.value.copy(
                        isGenerating = false,
                        regeneratingDate = null,
                        errorMessage = "$targetDate • $apiMsg",
                        rawResponsePreview = outcome.rawResponsePreview,
                        dayFeedbackDate = targetDate,
                        dayFeedbackMessage = apiMsg,
                        dayFeedbackIsError = true,
                        dayFeedbackRawResponse = outcome.rawResponsePreview
                    )
                }
            }
        }
    }

    fun keepPendingPlan() {
        val review = _generationState.value.pendingReview ?: return
        viewModelScope.launch {
            repository.saveReviewedPlan(review)
            val allCleared = review.validationResult.missingDates.isEmpty() &&
                (review.validationResult.dayErrors.keys - review.acceptedDates).isEmpty()
            val msg = if (allCleared) {
                "${review.days.size} দিনের মিল প্ল্যান সফলভাবে সংরক্ষণ করা হয়েছে!"
            } else {
                "${review.days.size} দিনের মিল প্ল্যান সতর্কতাসহ সংরক্ষণ করা হয়েছে। চাইলে যেকোনো দিন সম্পাদনা করতে পারবেন।"
            }
            _generationState.value = MealGenerationUiState(
                isGenerating = false,
                lastSuccessMessage = msg
            )
            refreshGroceryList(weekNumber = _groceryUiState.value.selectedWeekNumber)
            _navigateToMealListEvents.tryEmit(MealListTab.SAVED_MONTHLY)
        }
    }

    fun acceptPendingDay(targetDate: String) {
        val review = _generationState.value.pendingReview ?: return
        val wasAccepted = targetDate in review.acceptedDates
        val updatedAccepted = if (wasAccepted) {
            review.acceptedDates - targetDate
        } else {
            review.acceptedDates + targetDate
        }
        val updatedReview = review.copy(acceptedDates = updatedAccepted)
        _generationState.value = _generationState.value.copy(
            pendingReview = updatedReview,
            errorMessage = null,
            lastSuccessMessage = if (wasAccepted) {
                "$targetDate-এর গ্রহণ বাতিল করা হয়েছে।"
            } else {
                "$targetDate-এর খাবার ত্রুটিসহ গ্রহণ করা হয়েছে।"
            },
            dayFeedbackDate = null,
            dayFeedbackMessage = null,
            dayFeedbackIsError = false,
            dayFeedbackRawResponse = null
        )
    }

    fun acceptSavedDay(day: MealPlanDayEntity) {
        viewModelScope.launch {
            val nowAccepted = repository.acceptSavedDay(day)
            _generationState.value = _generationState.value.copy(
                errorMessage = null,
                validationErrors = emptyList(),
                lastSuccessMessage = if (nowAccepted) {
                    "${day.date}-এর খাবার ত্রুটিসহ গ্রহণ করা হয়েছে।"
                } else {
                    "${day.date}-এর গ্রহণ বাতিল করা হয়েছে।"
                },
                dayFeedbackDate = null,
                dayFeedbackMessage = null,
                dayFeedbackIsError = false,
                dayFeedbackRawResponse = null
            )
        }
    }

    fun discardPendingPlan() {
        _generationState.value = MealGenerationUiState(
            lastSuccessMessage = "AI প্রস্তাবিত মিল প্ল্যান বাতিল করা হয়েছে।"
        )
    }

    fun updateDayManual(updatedDay: MealPlanDayEntity) {
        viewModelScope.launch {
            val result = repository.updateDayAndRevalidate(updatedDay)
            if (result.isValid) {
                _generationState.value = _generationState.value.copy(
                    errorMessage = null,
                    validationErrors = emptyList(),
                    lastSuccessMessage = "${updatedDay.date} আপডেট হয়েছে (সব নিয়ম সঠিক)।"
                )
            } else {
                _generationState.value = _generationState.value.copy(
                    errorMessage = "${updatedDay.date} সম্পাদনার পর কিছু নিয়ম ভঙ্গ হয়েছে:",
                    validationErrors = result.allErrorsForUi()
                )
            }
        }
    }

    fun deleteSelectedPlan() {
        val plan = selectedMonthPlan.value ?: return
        viewModelScope.launch {
            repository.deleteMealPlan(plan)
            val deletedMonthPrefix = String.format("%04d-%02d-", plan.year, plan.month)
            if (_offlineState.value.plan.any { it.date.startsWith(deletedMonthPrefix) }) {
                _offlineState.value = _offlineState.value.copy(isSavedToMonthlyPlan = false)
            }
            _generationState.value = MealGenerationUiState(lastSuccessMessage = "মাসিক মিল প্ল্যান মুছে ফেলা হয়েছে।")
        }
    }

    fun clearGenerationMessages() {
        _generationState.value = _generationState.value.copy(
            errorMessage = null,
            rawResponsePreview = null,
            validationErrors = emptyList(),
            lastSuccessMessage = null,
            dayFeedbackDate = null,
            dayFeedbackMessage = null,
            dayFeedbackIsError = false,
            dayFeedbackRawResponse = null
        )
    }

    // --- Grocery Planner ---
    fun selectGroceryWeek(weekNumber: Int) {
        _groceryUiState.value = _groceryUiState.value.copy(selectedWeekNumber = weekNumber, transferMessage = null)
        refreshGroceryList(weekNumber)
    }

    fun setServings(newServings: Int) {
        val clamped = newServings.coerceIn(1, 30)
        _groceryUiState.value = _groceryUiState.value.copy(servings = clamped)
        refreshGroceryList(_groceryUiState.value.selectedWeekNumber)
    }

    fun refreshGroceryList(weekNumber: Int = _groceryUiState.value.selectedWeekNumber) {
        val plan = selectedMonthPlan.value ?: return
        val servings = _groceryUiState.value.servings
        viewModelScope.launch {
            _groceryUiState.value = _groceryUiState.value.copy(isRefreshing = true)
            val outcome = repository.generateOrRefreshGroceryList(plan.id, weekNumber, servings)
            _groceryUiState.value = _groceryUiState.value.copy(
                isRefreshing = false,
                missingDishes = outcome.missingRecipeDishes
            )
        }
    }

    fun toggleGroceryPurchased(item: GroceryListItemEntity) {
        viewModelScope.launch { repository.toggleGroceryItemPurchased(item) }
    }

    fun updateGroceryQty(item: GroceryListItemEntity, qty: Double) {
        viewModelScope.launch { repository.updateGroceryItemQuantity(item, qty) }
    }

    fun addCustomGroceryItem(name: String, category: String, qty: Double, unit: String) {
        val list = activeGroceryList.value ?: return
        viewModelScope.launch { repository.addCustomGroceryItem(list.id, name, category, qty, unit) }
    }

    fun deleteGroceryItem(item: GroceryListItemEntity) {
        viewModelScope.launch { repository.deleteGroceryItem(item) }
    }

    fun resetPurchased() {
        val list = activeGroceryList.value ?: return
        viewModelScope.launch { repository.resetPurchasedStatus(list.id) }
    }

    fun prepareBazarTransferPreview() {
        val list = activeGroceryList.value ?: return
        val currentBazarMonth = prefs.getDefaultCurrentMonthKey()
        viewModelScope.launch {
            val preview = repository.previewBazarTransfer(list.id, currentBazarMonth)
            _groceryUiState.value = _groceryUiState.value.copy(transferPreview = preview)
        }
    }

    fun dismissBazarTransferPreview() {
        _groceryUiState.value = _groceryUiState.value.copy(transferPreview = null)
    }

    fun confirmBazarTransfer(updateExistingQuantities: Boolean) {
        val list = activeGroceryList.value ?: return
        val currentBazarMonth = prefs.getDefaultCurrentMonthKey()
        viewModelScope.launch {
            val summary: BazarTransferSummary = repository.executeBazarTransfer(
                groceryListId = list.id,
                bazarMonthKey = currentBazarMonth,
                updateExistingQuantities = updateExistingQuantities
            )
            _groceryUiState.value = _groceryUiState.value.copy(
                transferPreview = null,
                transferMessage = "বাজার তালিকায় ${summary.insertedCount}টি নতুন আইটেম যোগ ও ${summary.updatedCount}টি আপডেট হয়েছে।"
            )
        }
    }
}
