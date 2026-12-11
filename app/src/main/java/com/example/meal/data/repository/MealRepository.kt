package com.example.meal.data.repository

import androidx.room.withTransaction
import com.example.data.db.AppDatabase
import com.example.data.model.ItemEntity
import com.example.domain.PriceCalculator
import com.example.meal.data.model.AiConfigurationEntity
import com.example.meal.data.model.AiConnectionStatus
import com.example.meal.data.model.CurryFishMappingEntity
import com.example.meal.data.model.DayValidationStatus
import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodItemIngredientEntity
import com.example.meal.data.model.FoodRecipeIngredient
import com.example.meal.data.model.GroceryListEntity
import com.example.meal.data.model.GroceryListItemEntity
import com.example.meal.data.model.IngredientEntity
import com.example.meal.data.model.MealPlanDayEntity
import com.example.meal.data.model.MealPlanEntity
import com.example.meal.data.model.MealPlanSource
import com.example.meal.data.model.MealPlanStatus
import com.example.meal.data.model.OfflineMealPlanCacheEntity
import com.example.meal.data.remote.GeminiCallResult
import com.example.meal.data.remote.GeminiClient
import com.example.meal.data.remote.GeminiModelOption
import com.example.meal.data.security.ApiKeyCryptoHelper
import com.example.meal.data.seed.MealDatabaseSeeder
import com.example.meal.domain.BazarTransferPlan
import com.example.meal.domain.BazarTransferPlanner
import com.example.meal.domain.GroceryAggregator
import com.example.meal.domain.MealCalendarHelper
import com.example.meal.domain.MealJsonCodec
import com.example.meal.domain.MealPlanPromptBuilder
import com.example.meal.domain.MealPlanValidator
import com.example.meal.domain.MealValidationResult
import com.example.meal.domain.MissingIngredientDish
import com.example.meal.domain.ParsedDayPlan
import com.example.meal.domain.offline.OfflineDayPlan
import com.example.meal.domain.offline.OfflineGenerationOutcome
import com.example.meal.domain.offline.OfflineMealExporter
import com.example.meal.domain.offline.OfflineMealGenerator
import com.example.meal.domain.offline.OfflineMealPlanSettings
import com.example.meal.domain.offline.OfflineMealValidator
import com.example.meal.domain.offline.OfflinePlanType
import com.example.meal.domain.offline.OfflineValidationReport
import com.example.meal.domain.offline.toOfflineFoodItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

data class PendingMealPlanReview(
    val month: Int,
    val year: Int,
    val days: List<ParsedDayPlan>,
    val validationResult: MealValidationResult,
    val rawAiJson: String,
    val isWeekRegeneration: Boolean = false,
    val regeneratedWeekNumber: Int? = null,
    val lastSingleDayItemsChanged: Boolean = true,
    val lastSingleDayRawJson: String? = null,
    val acceptedDates: Set<String> = emptySet()
)

sealed class MealGenerationOutcome {
    data class ReadyForReview(val review: PendingMealPlanReview) : MealGenerationOutcome()
    data class ApiError(val message: String, val rawResponsePreview: String? = null) : MealGenerationOutcome()
}

sealed class SingleDaySavedRegenerateOutcome {
    data class Updated(
        val targetDate: String,
        val validationResult: MealValidationResult,
        val itemsChanged: Boolean = true,
        val rawResponsePreview: String? = null
    ) : SingleDaySavedRegenerateOutcome()
    data class ApiError(val message: String, val rawResponsePreview: String? = null) : SingleDaySavedRegenerateOutcome()
}

data class GroceryRefreshOutcome(
    val list: GroceryListEntity,
    val missingRecipeDishes: List<MissingIngredientDish>
)

data class BazarTransferSummary(
    val insertedCount: Int,
    val updatedCount: Int,
    val skippedIncompatibleCount: Int
)

data class CachedOfflinePlanData(
    val planType: OfflinePlanType,
    val startDate: String,
    val endDate: String,
    val dalMin: Int,
    val saladProb: Double,
    val maxAttempts: Int,
    val plan: List<OfflineDayPlan>,
    val report: OfflineValidationReport,
    val warnings: List<String>
)

class MealRepository(
    private val db: AppDatabase,
    private val cryptoHelper: ApiKeyCryptoHelper,
    private val geminiClient: GeminiClient = GeminiClient()
) {
    private val foodDao = db.foodDao()
    private val mealPlanDao = db.mealPlanDao()
    private val groceryListDao = db.groceryListDao()
    private val aiConfigDao = db.aiConfigDao()
    private val bazarCategoryDao = db.categoryDao()
    private val bazarItemDao = db.itemDao()
    private val bazarPurchaseDao = db.itemPurchaseDao()

    companion object {
        private const val MAX_AI_CORRECTION_RETRIES = 1
    }

    suspend fun ensureSeeded() {
        MealDatabaseSeeder.ensureSeeded(db)
    }

    // --- Flows ---
    fun getAllCategories(): Flow<List<FoodCategoryEntity>> = foodDao.getAllCategories()
    fun getAllFoodItems(): Flow<List<FoodItemEntity>> = foodDao.getAllFoodItems()
    fun getAllIngredients(): Flow<List<IngredientEntity>> = foodDao.getAllIngredients()
    fun getAllRecipeIngredients(): Flow<List<FoodRecipeIngredient>> = foodDao.getAllRecipeIngredients()
    fun getAllMealPlans(): Flow<List<MealPlanEntity>> = mealPlanDao.getAllMealPlans()
    fun getMealPlanForMonth(month: Int, year: Int): Flow<MealPlanEntity?> = mealPlanDao.getMealPlanForMonth(month, year)
    fun getDaysForPlan(mealPlanId: Long): Flow<List<MealPlanDayEntity>> = mealPlanDao.getDaysForPlan(mealPlanId)
    fun getGroceryListsForPlan(mealPlanId: Long): Flow<List<GroceryListEntity>> = groceryListDao.getListsForPlan(mealPlanId)
    fun getGroceryItemsForList(listId: Long): Flow<List<GroceryListItemEntity>> = groceryListDao.getItemsForList(listId)
    fun getAiConfig(): Flow<AiConfigurationEntity?> = aiConfigDao.getConfig()
    fun getAllCurryFishMappings(): Flow<List<CurryFishMappingEntity>> = foodDao.getAllCurryFishMappings()
    fun getOfflineMealPlanCache(): Flow<OfflineMealPlanCacheEntity?> = foodDao.getOfflineMealPlanCache()

    // --- Category & Food Item CRUD ---
    suspend fun addCategory(name: String, description: String, mealSlot: String, categoryType: String): Long {
        val maxOrder = foodDao.getAllCategoriesSync().maxOfOrNull { it.sortOrder } ?: 0
        return foodDao.insertCategory(
            FoodCategoryEntity(
                name = name.trim(),
                description = description.trim(),
                categoryType = categoryType,
                mealSlot = mealSlot,
                sortOrder = maxOrder + 1,
                isActive = true
            )
        )
    }

    suspend fun updateCategory(category: FoodCategoryEntity) {
        foodDao.updateCategory(category)
    }

    suspend fun deleteCategory(category: FoodCategoryEntity): Boolean {
        val count = foodDao.getFoodCountForCategory(category.id)
        if (count > 0) return false
        foodDao.deleteCategory(category)
        return true
    }

    suspend fun deleteCategoryForce(category: FoodCategoryEntity) {
        foodDao.deleteCategory(category)
    }

    suspend fun addFoodItem(item: FoodItemEntity): Long = foodDao.insertFoodItem(item)
    suspend fun updateFoodItem(item: FoodItemEntity) = foodDao.updateFoodItem(item)
    suspend fun deleteFoodItem(item: FoodItemEntity) = foodDao.deleteFoodItem(item)
    suspend fun toggleFoodActive(item: FoodItemEntity) {
        foodDao.updateFoodItem(item.copy(isActive = !item.isActive))
    }

    suspend fun moveFoodToCategory(item: FoodItemEntity, targetCategoryId: Long) {
        foodDao.updateFoodItem(item.copy(categoryId = targetCategoryId))
    }

    suspend fun setAllFoodsActive(isActive: Boolean) {
        foodDao.setAllFoodsActive(isActive)
    }

    suspend fun updateCurryFishMapping(curryFoodId: Long, allowedFishIds: Set<Long>) {
        foodDao.upsertCurryFishMapping(
            CurryFishMappingEntity(
                curryFoodId = curryFoodId,
                allowedFishIdsJson = MealJsonCodec.encodeIdList(allowedFishIds.sorted()),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getCurryFishMappingMapSync(): Map<Long, Set<Long>> {
        return foodDao.getAllCurryFishMappingsSync().associate { row ->
            row.curryFoodId to MealJsonCodec.decodeIdList(row.allowedFishIdsJson).toSet()
        }
    }

    // --- Offline Meal Planner ---
    suspend fun generateOfflinePlan(
        settings: OfflineMealPlanSettings,
        shouldContinue: () -> Boolean = { true }
    ): OfflineGenerationOutcome {
        val categories = foodDao.getAllCategoriesSync().associateBy { it.id }
        val allFoods = foodDao.getAllFoodItemsSync()
        val mapping = getCurryFishMappingMapSync()
        val offlineFoods = allFoods.map { it.toOfflineFoodItem(categories) }

        val outcome = withContext(Dispatchers.Default) {
            OfflineMealGenerator().generate(
                allFoods = offlineFoods,
                settings = settings,
                curryFishMapping = mapping,
                shouldContinue = shouldContinue
            )
        }

        if (outcome is OfflineGenerationOutcome.Success && outcome.plan.isNotEmpty()) {
            foodDao.upsertOfflineMealPlanCache(
                OfflineMealPlanCacheEntity(
                    id = 1L,
                    planType = settings.planType.name,
                    startDate = outcome.plan.first().date,
                    endDate = outcome.plan.last().date,
                    dalMin = settings.dalMin,
                    saladProb = settings.saladProb,
                    maxAttempts = settings.maxAttempts,
                    planJson = OfflineMealExporter.encodeCacheJson(outcome.plan),
                    warningsJson = MealJsonCodec.encodeStringList(outcome.warnings),
                    createdAt = System.currentTimeMillis()
                )
            )
        }
        return outcome
    }

    suspend fun revalidateOfflinePlan(
        plan: List<OfflineDayPlan>,
        dalMin: Int
    ): OfflineValidationReport {
        val mapping = getCurryFishMappingMapSync()
        return withContext(Dispatchers.Default) {
            OfflineMealValidator.validatePlan(
                plan = plan,
                dalMin = dalMin,
                curryFishMapping = mapping
            )
        }
    }

    suspend fun loadCachedOfflinePlan(): CachedOfflinePlanData? {
        val cache = foodDao.getOfflineMealPlanCacheSync() ?: return null
        val categories = foodDao.getAllCategoriesSync().associateBy { it.id }
        val allFoods = foodDao.getAllFoodItemsSync()
        val offlineById = allFoods.associate { it.id to it.toOfflineFoodItem(categories) }
        val plan = OfflineMealExporter.decodeCacheJson(cache.planJson, offlineById)
        if (plan.isEmpty()) return null
        val mapping = getCurryFishMappingMapSync()
        val report = withContext(Dispatchers.Default) {
            OfflineMealValidator.validatePlan(plan, cache.dalMin, mapping)
        }
        val warnings = MealJsonCodec.decodeStringList(cache.warningsJson)
        val planType = runCatching { OfflinePlanType.valueOf(cache.planType) }
            .getOrDefault(OfflinePlanType.MONTH)
        return CachedOfflinePlanData(
            planType = planType,
            startDate = cache.startDate,
            endDate = cache.endDate,
            dalMin = cache.dalMin,
            saladProb = cache.saladProb,
            maxAttempts = cache.maxAttempts,
            plan = plan,
            report = report,
            warnings = warnings
        )
    }

    suspend fun clearOfflinePlanCache() {
        foodDao.clearOfflineMealPlanCache()
    }

    suspend fun saveOfflinePlanToMonth(plan: List<OfflineDayPlan>): Pair<Int, Int>? {
        if (plan.isEmpty()) return null
        val allFoods = foodDao.getAllFoodItemsSync()
        val categories = foodDao.getAllCategoriesSync()
        val mapping = getCurryFishMappingMapSync()

        val parsedByMonth = plan.map { it.toParsedDayPlan() }
            .groupBy { d ->
                val parts = d.date.split("-")
                val year = parts.getOrNull(0)?.toIntOrNull() ?: return@groupBy null
                val month = parts.getOrNull(1)?.toIntOrNull() ?: return@groupBy null
                month to year
            }

        var firstTarget: Pair<Int, Int>? = null
        db.withTransaction {
            parsedByMonth.forEach { (monthYear, daysInMonth) ->
                if (monthYear == null) return@forEach
                if (firstTarget == null) firstTarget = monthYear
                val (m, y) = monthYear
                val existing = mealPlanDao.getMealPlanForMonthSync(m, y)
                val existingDays = existing?.let { mealPlanDao.getDaysForPlanSync(it.id) }
                    ?.map { MealJsonCodec.dayEntityToParsed(it) }
                    .orEmpty()
                val newByDate = daysInMonth.associateBy { it.date }
                val mergedDays = (existingDays.filter { it.date !in newByDate } + daysInMonth)
                    .sortedBy { it.date }

                val (prevM, prevY) = MealCalendarHelper.previousMonthAndYear(m, y)
                val prevPlan = mealPlanDao.getMealPlanForMonthSync(prevM, prevY)
                val prevLastDay = prevPlan?.let { mealPlanDao.getLastDayOfPlanSync(it.id) }
                    ?.let { MealJsonCodec.dayEntityToParsed(it) }

                val validation = MealPlanValidator.validatePlan(
                    month = m,
                    year = y,
                    days = mergedDays,
                    allFoods = allFoods,
                    allCategories = categories,
                    previousMonthLastDay = prevLastDay,
                    curryFishMapping = mapping
                )
                persistValidatedPlan(
                    month = m,
                    year = y,
                    days = mergedDays,
                    validation = validation,
                    source = MealPlanSource.OFFLINE
                )
            }
        }
        return firstTarget
    }

    // --- Ingredient & Recipe CRUD ---
    suspend fun addIngredientToFood(
        foodItemId: Long,
        ingredientName: String,
        ingredientCategory: String,
        quantity: Double,
        unit: String
    ) {
        val cleanName = ingredientName.trim()
        if (cleanName.isEmpty() || quantity <= 0.0) return
        db.withTransaction {
            val existing = foodDao.findIngredientByName(cleanName)
            val ingId = existing?.id ?: foodDao.insertIngredient(
                IngredientEntity(
                    name = cleanName,
                    category = ingredientCategory.ifBlank { "সাধারণ" },
                    defaultUnit = unit
                )
            )
            foodDao.insertFoodItemIngredient(
                FoodItemIngredientEntity(
                    foodItemId = foodItemId,
                    ingredientId = ingId,
                    quantity = quantity,
                    unit = unit
                )
            )
        }
    }

    suspend fun updateFoodIngredient(relationId: Long, foodItemId: Long, ingredientId: Long, quantity: Double, unit: String) {
        if (quantity <= 0.0) return
        foodDao.updateFoodItemIngredient(
            FoodItemIngredientEntity(
                id = relationId,
                foodItemId = foodItemId,
                ingredientId = ingredientId,
                quantity = quantity,
                unit = unit
            )
        )
    }

    suspend fun deleteFoodIngredient(relationId: Long) {
        foodDao.deleteFoodItemIngredientById(relationId)
    }

    suspend fun addMasterIngredient(name: String, category: String, defaultUnit: String): Boolean {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return false
        val existing = foodDao.findIngredientByName(cleanName)
        if (existing != null) {
            foodDao.updateIngredient(
                existing.copy(
                    category = category.ifBlank { existing.category },
                    defaultUnit = defaultUnit.ifBlank { existing.defaultUnit }
                )
            )
            return true
        }
        val insertedId = foodDao.insertIngredient(
            IngredientEntity(
                name = cleanName,
                category = category.ifBlank { "সাধারণ" },
                defaultUnit = defaultUnit.ifBlank { "গ্রাম" }
            )
        )
        return insertedId > 0L
    }

    suspend fun updateMasterIngredient(ingredient: IngredientEntity): Boolean {
        val cleanName = ingredient.name.trim()
        if (cleanName.isEmpty()) return false
        val conflict = foodDao.findIngredientByNameExcluding(cleanName, ingredient.id)
        if (conflict != null) return false
        foodDao.updateIngredient(
            ingredient.copy(
                name = cleanName,
                category = ingredient.category.ifBlank { "সাধারণ" },
                defaultUnit = ingredient.defaultUnit.ifBlank { "গ্রাম" }
            )
        )
        return true
    }

    suspend fun deleteMasterIngredient(ingredient: IngredientEntity) {
        foodDao.deleteIngredient(ingredient)
    }

    // --- AI Configuration ---
    suspend fun loadDecryptedApiKey(): String = cryptoHelper.loadApiKey()

    suspend fun fetchModels(apiKey: String): GeminiCallResult<List<GeminiModelOption>> {
        return geminiClient.fetchAvailableModels(apiKey)
    }

    suspend fun invalidateAiVerification(selectedModel: String) {
        val current = aiConfigDao.getConfigSync() ?: AiConfigurationEntity()
        aiConfigDao.upsertConfig(
            current.copy(
                selectedModel = selectedModel,
                lastConnectionStatus = AiConnectionStatus.UNVERIFIED,
                lastStatusMessage = "API Key বা মডেল পরিবর্তন হয়েছে — পুনরায় Test Connection করুন।",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun testConnection(apiKey: String, selectedModel: String): GeminiCallResult<String> {
        val result = geminiClient.testConnection(apiKey, selectedModel)
        val keyRef = cryptoHelper.saveApiKey(apiKey)
        when (result) {
            is GeminiCallResult.Success -> {
                aiConfigDao.upsertConfig(
                    AiConfigurationEntity(
                        id = 1L,
                        provider = "google_ai_studio",
                        selectedModel = GeminiClient.normalizeModelId(selectedModel),
                        encryptedApiKeyReference = keyRef,
                        lastConnectionStatus = AiConnectionStatus.VERIFIED,
                        lastStatusMessage = result.data,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            is GeminiCallResult.Failure -> {
                aiConfigDao.upsertConfig(
                    AiConfigurationEntity(
                        id = 1L,
                        provider = "google_ai_studio",
                        selectedModel = GeminiClient.normalizeModelId(selectedModel),
                        encryptedApiKeyReference = keyRef,
                        lastConnectionStatus = AiConnectionStatus.FAILED,
                        lastStatusMessage = result.userMessage,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
        return result
    }

    suspend fun saveAiConfig(apiKey: String, selectedModel: String) {
        val keyRef = cryptoHelper.saveApiKey(apiKey)
        val existing = aiConfigDao.getConfigSync()
        val normalizedModel = GeminiClient.normalizeModelId(selectedModel)
        val samePair = existing != null &&
            existing.encryptedApiKeyReference == keyRef &&
            existing.selectedModel == normalizedModel &&
            existing.lastConnectionStatus == AiConnectionStatus.VERIFIED

        aiConfigDao.upsertConfig(
            AiConfigurationEntity(
                id = 1L,
                provider = "google_ai_studio",
                selectedModel = normalizedModel,
                encryptedApiKeyReference = keyRef,
                lastConnectionStatus = if (samePair) AiConnectionStatus.VERIFIED else AiConnectionStatus.UNVERIFIED,
                lastStatusMessage = if (samePair) {
                    existing!!.lastStatusMessage
                } else {
                    "কনফিগারেশন সংরক্ষিত হয়েছে। প্ল্যান তৈরির আগে Test Connection করুন।"
                },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    // --- Meal Plan Generation & Validation ---
    suspend fun getExistingPlanSync(month: Int, year: Int): MealPlanEntity? {
        return mealPlanDao.getMealPlanForMonthSync(month, year)
    }

    suspend fun generateMonthlyPlan(
        month: Int,
        year: Int,
        preserveLockedItems: Boolean = true,
        onProgress: (String) -> Unit = {}
    ): MealGenerationOutcome {
        val config = aiConfigDao.getConfigSync()
        val apiKey = cryptoHelper.loadApiKey()
        if (config == null || config.lastConnectionStatus != AiConnectionStatus.VERIFIED || apiKey.isBlank()) {
            return MealGenerationOutcome.ApiError("আগে AI Configuration থেকে API সংযোগ যাচাই (Test Connection) করুন।")
        }

        val categories = foodDao.getAllCategoriesSync()
        val allFoods = foodDao.getAllFoodItemsSync()
        val activeFoods = allFoods.filter { it.isActive }
        if (activeFoods.isEmpty()) {
            return MealGenerationOutcome.ApiError("ডাটাবেজে কোনো সক্রিয় খাবার নেই। আগে খাবার সক্রিয় করুন।")
        }

        val existingPlan = mealPlanDao.getMealPlanForMonthSync(month, year)
        val lockedDays = if (preserveLockedItems && existingPlan != null) {
            mealPlanDao.getDaysForPlanSync(existingPlan.id).map { MealJsonCodec.dayEntityToParsed(it) }
        } else {
            emptyList()
        }

        val (prevM, prevY) = MealCalendarHelper.previousMonthAndYear(month, year)
        val prevPlan = mealPlanDao.getMealPlanForMonthSync(prevM, prevY)
        val prevMonthLastDay = prevPlan?.let { mealPlanDao.getLastDayOfPlanSync(it.id) }
            ?.let { MealJsonCodec.dayEntityToParsed(it) }

        onProgress("Gemini AI দিয়ে পুরো মাসের মিল প্ল্যান তৈরি হচ্ছে...")
        val prompt = MealPlanPromptBuilder.buildMonthlyPrompt(
            month = month,
            year = year,
            categories = categories,
            activeFoods = activeFoods,
            previousMonthLastDay = prevMonthLastDay,
            lockedDays = lockedDays
        )

        val initialResp = geminiClient.generateJsonContent(
            apiKey = apiKey,
            modelId = config.selectedModel,
            prompt = prompt,
            maxOutputTokens = 32768
        )
        if (initialResp is GeminiCallResult.Failure) {
            return MealGenerationOutcome.ApiError(initialResp.userMessage)
        }

        var rawJson = (initialResp as GeminiCallResult.Success).data
        var candidateDays = try {
            val rawParsed = MealJsonCodec.parseAiMonthlyJson(rawJson, allFoods)
            mergeLockedDays(rawParsed, lockedDays)
        } catch (_: Exception) {
            return MealGenerationOutcome.ApiError(
                message = "Gemini থেকে প্রাপ্ত JSON সঠিকভাবে পার্স করা যায়নি। নিচে উত্তর দেখুন:",
                rawResponsePreview = rawJson.take(1200)
            )
        }

        if (candidateDays.isEmpty()) {
            return MealGenerationOutcome.ApiError(
                message = "Gemini থেকে কোনো দিনের মিল প্ল্যান পাওয়া যায়নি।",
                rawResponsePreview = rawJson.take(1200)
            )
        }

        var validation = MealPlanValidator.validatePlan(
            month = month,
            year = year,
            days = candidateDays,
            allFoods = allFoods,
            allCategories = categories,
            previousMonthLastDay = prevMonthLastDay
        )

        var retryCount = 0
        while (!validation.isValid && retryCount < MAX_AI_CORRECTION_RETRIES) {
            retryCount++
            onProgress("নিয়ম যাচাই ও স্বয়ংক্রিয় সংশোধন চেষ্টা চলছে ($retryCount/$MAX_AI_CORRECTION_RETRIES)...")
            val correctionPrompt = MealPlanPromptBuilder.buildTargetedCorrectionPrompt(
                month = month,
                year = year,
                categories = categories,
                activeFoods = activeFoods,
                currentDays = candidateDays,
                validationResult = validation,
                previousMonthLastDay = prevMonthLastDay
            )
            val fixResp = geminiClient.generateJsonContent(
                apiKey = apiKey,
                modelId = config.selectedModel,
                prompt = correctionPrompt,
                maxOutputTokens = 32768
            )
            if (fixResp is GeminiCallResult.Success) {
                try {
                    val parsedFix = MealJsonCodec.parseAiMonthlyJson(fixResp.data, allFoods)
                    val mergedFix = mergeLockedDays(parsedFix, lockedDays)
                    if (mergedFix.isNotEmpty()) {
                        val fixValidation = MealPlanValidator.validatePlan(
                            month = month,
                            year = year,
                            days = mergedFix,
                            allFoods = allFoods,
                            allCategories = categories,
                            previousMonthLastDay = prevMonthLastDay
                        )
                        val oldErrorScore = validation.dayErrors.values.sumOf { it.size } + validation.missingDates.size
                        val newErrorScore = fixValidation.dayErrors.values.sumOf { it.size } + fixValidation.missingDates.size
                        if (newErrorScore <= oldErrorScore) {
                            candidateDays = mergedFix
                            validation = fixValidation
                            rawJson = fixResp.data
                        }
                    }
                } catch (_: Exception) {
                    // Keep initial parsed plan if fix JSON couldn't parse
                }
            }
        }

        return MealGenerationOutcome.ReadyForReview(
            PendingMealPlanReview(
                month = month,
                year = year,
                days = candidateDays.sortedBy { it.date },
                validationResult = validation,
                rawAiJson = rawJson,
                isWeekRegeneration = false
            )
        )
    }

    suspend fun regenerateWeek(
        mealPlanId: Long,
        weekNumber: Int,
        onProgress: (String) -> Unit = {}
    ): MealGenerationOutcome {
        val plan = mealPlanDao.getMealPlanById(mealPlanId)
            ?: return MealGenerationOutcome.ApiError("মিল প্ল্যান খুঁজে পাওয়া যায়নি।")
        val config = aiConfigDao.getConfigSync()
        val apiKey = cryptoHelper.loadApiKey()
        if (config == null || config.lastConnectionStatus != AiConnectionStatus.VERIFIED || apiKey.isBlank()) {
            return MealGenerationOutcome.ApiError("আগে AI Configuration থেকে API সংযোগ যাচাই করুন।")
        }

        val categories = foodDao.getAllCategoriesSync()
        val allFoods = foodDao.getAllFoodItemsSync()
        val activeFoods = allFoods.filter { it.isActive }

        val weekRanges = MealCalendarHelper.weekRangesForMonth(plan.month, plan.year)
        val targetRange = weekRanges.find { it.weekNumber == weekNumber }
            ?: return MealGenerationOutcome.ApiError("সপ্তাহ $weekNumber পাওয়া যায়নি।")

        val existingDays = mealPlanDao.getDaysForPlanSync(mealPlanId).map { MealJsonCodec.dayEntityToParsed(it) }
        val otherWeekDays = existingDays.filter { it.weekNumber != weekNumber }
        val lockedDaysInWeek = existingDays.filter { it.weekNumber == weekNumber }

        val (prevM, prevY) = MealCalendarHelper.previousMonthAndYear(plan.month, plan.year)
        val prevPlan = mealPlanDao.getMealPlanForMonthSync(prevM, prevY)
        val prevMonthLastDay = prevPlan?.let { mealPlanDao.getLastDayOfPlanSync(it.id) }
            ?.let { MealJsonCodec.dayEntityToParsed(it) }

        val dayBeforeWeek = if (weekNumber == 1) {
            prevMonthLastDay
        } else {
            otherWeekDays.filter { it.weekNumber == weekNumber - 1 }.maxByOrNull { it.date }
        }
        val dayAfterWeek = otherWeekDays.filter { it.weekNumber == weekNumber + 1 }.minByOrNull { it.date }

        onProgress("সপ্তাহ ${weekNumber}-এর খাবার পুনরায় তৈরি হচ্ছে...")
        val prompt = MealPlanPromptBuilder.buildSingleWeekRegeneratePrompt(
            month = plan.month,
            year = plan.year,
            weekRange = targetRange,
            categories = categories,
            activeFoods = activeFoods,
            dayBeforeWeek = dayBeforeWeek,
            dayAfterWeek = dayAfterWeek,
            lockedDaysInWeek = lockedDaysInWeek
        )

        val resp = geminiClient.generateJsonContent(
            apiKey = apiKey,
            modelId = config.selectedModel,
            prompt = prompt,
            maxOutputTokens = 16384
        )
        if (resp is GeminiCallResult.Failure) {
            return MealGenerationOutcome.ApiError(resp.userMessage)
        }

        var rawJson = (resp as GeminiCallResult.Success).data
        val newWeekDays = try {
            val parsed = MealJsonCodec.parseAiMonthlyJson(rawJson, allFoods)
                .map { it.copy(weekNumber = weekNumber) }
            mergeLockedDays(parsed, lockedDaysInWeek)
        } catch (_: Exception) {
            return MealGenerationOutcome.ApiError(
                message = "সাপ্তাহিক প্ল্যানের JSON পার্স করা যায়নি।",
                rawResponsePreview = rawJson.take(1200)
            )
        }

        val combinedDays = (otherWeekDays + newWeekDays).sortedBy { it.date }
        val validation = MealPlanValidator.validatePlan(
            month = plan.month,
            year = plan.year,
            days = combinedDays,
            allFoods = allFoods,
            allCategories = categories,
            previousMonthLastDay = prevMonthLastDay
        )

        return MealGenerationOutcome.ReadyForReview(
            PendingMealPlanReview(
                month = plan.month,
                year = plan.year,
                days = combinedDays,
                validationResult = validation,
                rawAiJson = rawJson,
                isWeekRegeneration = true,
                regeneratedWeekNumber = weekNumber
            )
        )
    }

    suspend fun repairPendingPlanWithAi(
        review: PendingMealPlanReview,
        onProgress: (String) -> Unit = {}
    ): MealGenerationOutcome {
        val config = aiConfigDao.getConfigSync()
        val apiKey = cryptoHelper.loadApiKey()
        if (config == null || config.lastConnectionStatus != AiConnectionStatus.VERIFIED || apiKey.isBlank()) {
            return MealGenerationOutcome.ApiError("আগে AI Configuration থেকে API সংযোগ যাচাই করুন।")
        }

        val categories = foodDao.getAllCategoriesSync()
        val allFoods = foodDao.getAllFoodItemsSync()
        val activeFoods = allFoods.filter { it.isActive }

        val (prevM, prevY) = MealCalendarHelper.previousMonthAndYear(review.month, review.year)
        val prevPlan = mealPlanDao.getMealPlanForMonthSync(prevM, prevY)
        val prevMonthLastDay = prevPlan?.let { mealPlanDao.getLastDayOfPlanSync(it.id) }
            ?.let { MealJsonCodec.dayEntityToParsed(it) }

        onProgress("ভঙ্গ হওয়া নিয়মগুলো AI দিয়ে ঠিক করা হচ্ছে...")
        val correctionPrompt = MealPlanPromptBuilder.buildTargetedCorrectionPrompt(
            month = review.month,
            year = review.year,
            categories = categories,
            activeFoods = activeFoods,
            currentDays = review.days,
            validationResult = review.validationResult,
            previousMonthLastDay = prevMonthLastDay
        )
        val fixResp = geminiClient.generateJsonContent(
            apiKey = apiKey,
            modelId = config.selectedModel,
            prompt = correctionPrompt,
            maxOutputTokens = 32768
        )
        if (fixResp is GeminiCallResult.Failure) {
            return MealGenerationOutcome.ApiError(fixResp.userMessage)
        }

        val rawFix = (fixResp as GeminiCallResult.Success).data
        val fixedDays = try {
            val parsed = MealJsonCodec.parseAiMonthlyJson(rawFix, allFoods)
            mergeLockedDays(parsed, review.days)
        } catch (_: Exception) {
            return MealGenerationOutcome.ApiError("সংশোধিত প্ল্যানের JSON পার্স করা যায়নি।", rawFix.take(1200))
        }

        val newValidation = MealPlanValidator.validatePlan(
            month = review.month,
            year = review.year,
            days = fixedDays,
            allFoods = allFoods,
            allCategories = categories,
            previousMonthLastDay = prevMonthLastDay
        )

        return MealGenerationOutcome.ReadyForReview(
            review.copy(
                days = fixedDays.sortedBy { it.date },
                validationResult = newValidation,
                rawAiJson = rawFix
            )
        )
    }

    suspend fun regenerateSingleDayInReview(
        review: PendingMealPlanReview,
        targetDate: String,
        onProgress: (String) -> Unit = {}
    ): MealGenerationOutcome {
        val result = requestSingleDayUpdate(
            month = review.month,
            year = review.year,
            targetDate = targetDate,
            currentDays = review.days,
            targetErrors = review.validationResult.dayErrors[targetDate].orEmpty(),
            onProgress = onProgress
        )
        return when (result) {
            is SingleDayAiResult.Success -> {
                val updatedDays = replaceSingleDay(review.days, result.newDay)
                val newValidation = result.validationResult
                MealGenerationOutcome.ReadyForReview(
                    review.copy(
                        days = updatedDays,
                        validationResult = newValidation,
                        rawAiJson = "// Updated $targetDate:\n${result.rawJson}\n\n${review.rawAiJson}",
                        lastSingleDayItemsChanged = result.itemsChanged,
                        lastSingleDayRawJson = result.rawJson.take(1200),
                        acceptedDates = review.acceptedDates - targetDate
                    )
                )
            }
            is SingleDayAiResult.Failure -> {
                MealGenerationOutcome.ApiError(result.message, result.rawPreview)
            }
        }
    }

    suspend fun regenerateSingleDayInSavedPlan(
        mealPlanId: Long,
        targetDate: String,
        onProgress: (String) -> Unit = {}
    ): SingleDaySavedRegenerateOutcome {
        val plan = mealPlanDao.getMealPlanById(mealPlanId)
            ?: return SingleDaySavedRegenerateOutcome.ApiError("মিল প্ল্যান খুঁজে পাওয়া যায়নি।")
        val existingEntities = mealPlanDao.getDaysForPlanSync(mealPlanId)
        val parsedDays = existingEntities.map { MealJsonCodec.dayEntityToParsed(it) }
        val targetEntity = existingEntities.find { it.date == targetDate }
            ?: return SingleDaySavedRegenerateOutcome.ApiError("$targetDate তারিখের তথ্য পাওয়া যায়নি।")
        val targetErrors = MealJsonCodec.decodeStringList(targetEntity.validationErrorsJson)
        val previouslyAcceptedDates = existingEntities
            .filter { it.validationStatus == DayValidationStatus.ACCEPTED && it.date != targetDate }
            .map { it.date }
            .toSet()

        val result = requestSingleDayUpdate(
            month = plan.month,
            year = plan.year,
            targetDate = targetDate,
            currentDays = parsedDays,
            targetErrors = targetErrors,
            onProgress = onProgress
        )
        return when (result) {
            is SingleDayAiResult.Failure -> {
                SingleDaySavedRegenerateOutcome.ApiError(result.message, result.rawPreview)
            }
            is SingleDayAiResult.Success -> {
                val updatedDays = replaceSingleDay(parsedDays, result.newDay)
                val validation = result.validationResult
                if (result.itemsChanged) {
                    db.withTransaction {
                        val entityByDate = existingEntities.associateBy { it.date }
                        updatedDays.forEach { d ->
                            val existingId = entityByDate[d.date]?.id ?: 0L
                            val errs = validation.dayErrors[d.date].orEmpty()
                            val isAccepted = d.date in previouslyAcceptedDates && errs.isNotEmpty()
                            mealPlanDao.updateDay(
                                MealJsonCodec.parsedToDayEntity(
                                    parsed = d,
                                    mealPlanId = plan.id,
                                    existingId = existingId,
                                    errors = errs,
                                    isAccepted = isAccepted
                                )
                            )
                        }
                        val allCleared = validation.missingDates.isEmpty() &&
                            (validation.dayErrors.keys - previouslyAcceptedDates).isEmpty()
                        mealPlanDao.updateMealPlan(
                            plan.copy(
                                status = if (allCleared) MealPlanStatus.SAVED else MealPlanStatus.DRAFT,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }
                SingleDaySavedRegenerateOutcome.Updated(
                    targetDate = targetDate,
                    validationResult = validation,
                    itemsChanged = result.itemsChanged,
                    rawResponsePreview = result.rawJson.take(1200)
                )
            }
        }
    }

    private sealed class SingleDayAiResult {
        data class Success(
            val newDay: ParsedDayPlan,
            val rawJson: String,
            val itemsChanged: Boolean,
            val validationResult: MealValidationResult
        ) : SingleDayAiResult()
        data class Failure(val message: String, val rawPreview: String? = null) : SingleDayAiResult()
    }

    private suspend fun requestSingleDayUpdate(
        month: Int,
        year: Int,
        targetDate: String,
        currentDays: List<ParsedDayPlan>,
        targetErrors: List<String>,
        onProgress: (String) -> Unit
    ): SingleDayAiResult {
        val config = aiConfigDao.getConfigSync()
        val apiKey = cryptoHelper.loadApiKey()
        if (config == null || config.lastConnectionStatus != AiConnectionStatus.VERIFIED || apiKey.isBlank()) {
            return SingleDayAiResult.Failure("আগে AI Configuration থেকে API সংযোগ যাচাই (Test Connection) করুন।")
        }

        val categories = foodDao.getAllCategoriesSync()
        val allFoods = foodDao.getAllFoodItemsSync()
        val activeFoods = allFoods.filter { it.isActive }
        if (activeFoods.isEmpty()) {
            return SingleDayAiResult.Failure("ডাটাবেজে কোনো নির্বাচিত খাবার নেই।")
        }

        val (prevM, prevY) = MealCalendarHelper.previousMonthAndYear(month, year)
        val prevPlan = mealPlanDao.getMealPlanForMonthSync(prevM, prevY)
        val prevMonthLastDay = prevPlan?.let { mealPlanDao.getLastDayOfPlanSync(it.id) }
            ?.let { MealJsonCodec.dayEntityToParsed(it) }
        val existingDay = currentDays.find { it.date == targetDate }

        suspend fun callAndEvaluate(attempt: Int, feedback: String?, temp: Double): Pair<SingleDayAiResult?, Boolean> {
            onProgress(
                if (attempt == 1) "$targetDate-এর খাবার AI দিয়ে পুনরায় তৈরি হচ্ছে..."
                else "$targetDate-এর জন্য নতুন বিকল্প খাবার চাওয়া হচ্ছে (চেষ্টা ২/২)..."
            )
            val prompt = MealPlanPromptBuilder.buildSingleDayRegeneratePrompt(
                month = month,
                year = year,
                targetDate = targetDate,
                targetErrors = targetErrors,
                currentDays = currentDays,
                categories = categories,
                activeFoods = activeFoods,
                previousMonthLastDay = prevMonthLastDay,
                previousAttemptFeedback = feedback
            )
            val resp = geminiClient.generateJsonContent(
                apiKey = apiKey,
                modelId = config.selectedModel,
                prompt = prompt,
                maxOutputTokens = 8192,
                temperature = temp
            )
            if (resp is GeminiCallResult.Failure) {
                return SingleDayAiResult.Failure(resp.userMessage) to false
            }
            val rawJson = (resp as GeminiCallResult.Success).data
            val parsedList = try {
                MealJsonCodec.parseAiMonthlyJson(rawJson, allFoods)
            } catch (_: Exception) {
                return SingleDayAiResult.Failure(
                    message = "$targetDate-এর AI JSON উত্তর সঠিকভাবে পার্স করা যায়নি।",
                    rawPreview = rawJson.take(1200)
                ) to false
            }
            val matched = parsedList.find { it.date == targetDate } ?: parsedList.firstOrNull()
                ?: return SingleDayAiResult.Failure(
                    message = "AI থেকে $targetDate-এর নতুন খাবার পাওয়া যায়নি।",
                    rawPreview = rawJson.take(1200)
                ) to false

            val dayOfMonth = targetDate.split("-").lastOrNull()?.toIntOrNull() ?: 1
            val normalizedDay = matched.copy(
                date = targetDate,
                dayName = existingDay?.dayName ?: MealCalendarHelper.bengaliDayName(targetDate),
                weekNumber = existingDay?.weekNumber ?: MealCalendarHelper.weekNumberForDay(dayOfMonth)
            )
            val updatedDays = replaceSingleDay(currentDays, normalizedDay)
            val validation = MealPlanValidator.validatePlan(
                month = month,
                year = year,
                days = updatedDays,
                allFoods = allFoods,
                allCategories = categories,
                previousMonthLastDay = prevMonthLastDay
            )
            val changed = !isSameMealSelections(existingDay, normalizedDay)
            return SingleDayAiResult.Success(
                newDay = normalizedDay,
                rawJson = rawJson,
                itemsChanged = changed,
                validationResult = validation
            ) to true
        }

        val (firstResult, firstApiOk) = callAndEvaluate(attempt = 1, feedback = null, temp = 0.55)
        if (!firstApiOk || firstResult !is SingleDayAiResult.Success) {
            return firstResult ?: SingleDayAiResult.Failure("AI অনুরোধ ব্যর্থ হয়েছে।")
        }

        val firstTargetErrors = firstResult.validationResult.dayErrors[targetDate].orEmpty()
        if (firstResult.itemsChanged && firstTargetErrors.isEmpty()) {
            return firstResult
        }

        // Retry once with higher temperature & explicit feedback if AI returned identical items or still violated rules
        val retryReason = buildString {
            if (!firstResult.itemsChanged) {
                append("Your previous response returned the EXACT SAME food IDs for $targetDate and changed nothing. Pick DIFFERENT valid items now.")
            } else {
                append("Your previous response for $targetDate STILL broke rules:\n")
                firstTargetErrors.forEach { append("- $it\n") }
                append("Fix all of these violations on $targetDate using different valid items.")
            }
        }
        val (retryResult, retryApiOk) = callAndEvaluate(attempt = 2, feedback = retryReason, temp = 0.85)
        if (retryApiOk && retryResult is SingleDayAiResult.Success) {
            val retryErrorsCount = retryResult.validationResult.dayErrors[targetDate].orEmpty().size
            val firstErrorsCount = firstTargetErrors.size
            if (retryResult.itemsChanged && (!firstResult.itemsChanged || retryErrorsCount <= firstErrorsCount)) {
                return retryResult
            }
        }
        return firstResult
    }

    private fun isSameMealSelections(a: ParsedDayPlan?, b: ParsedDayPlan): Boolean {
        if (a == null) return false
        return a.mealType == b.mealType &&
            a.breakfastItemIds == b.breakfastItemIds &&
            a.lunchVegetableIds == b.lunchVegetableIds &&
            a.lunchCurryIds == b.lunchCurryIds &&
            a.lunchBhortaIds == b.lunchBhortaIds &&
            a.lunchDalIncluded == b.lunchDalIncluded &&
            a.lunchSaladIds == b.lunchSaladIds &&
            a.lunchExtraIds == b.lunchExtraIds &&
            a.dinnerItemIds == b.dinnerItemIds
    }

    private fun replaceSingleDay(currentDays: List<ParsedDayPlan>, replacement: ParsedDayPlan): List<ParsedDayPlan> {
        val withoutTarget = currentDays.filterNot { it.date == replacement.date }
        return (withoutTarget + replacement).sortedBy { it.date }
    }

    private suspend fun validateDaysWithPrevMonth(
        month: Int,
        year: Int,
        days: List<ParsedDayPlan>,
        allFoods: List<FoodItemEntity>,
        allCategories: List<FoodCategoryEntity>
    ): MealValidationResult {
        val (prevM, prevY) = MealCalendarHelper.previousMonthAndYear(month, year)
        val prevPlan = mealPlanDao.getMealPlanForMonthSync(prevM, prevY)
        val prevMonthLastDay = prevPlan?.let { mealPlanDao.getLastDayOfPlanSync(it.id) }
            ?.let { MealJsonCodec.dayEntityToParsed(it) }

        return MealPlanValidator.validatePlan(
            month = month,
            year = year,
            days = days,
            allFoods = allFoods,
            allCategories = allCategories,
            previousMonthLastDay = prevMonthLastDay
        )
    }

    suspend fun saveReviewedPlan(review: PendingMealPlanReview): Long {
        return persistValidatedPlan(
            month = review.month,
            year = review.year,
            days = review.days,
            validation = review.validationResult,
            source = MealPlanSource.AI,
            acceptedDates = review.acceptedDates
        )
    }

    suspend fun acceptSavedDay(dayEntity: MealPlanDayEntity): Boolean {
        return db.withTransaction {
            val plan = mealPlanDao.getMealPlanById(dayEntity.mealPlanId) ?: return@withTransaction false
            val currentlyAccepted = dayEntity.validationStatus == DayValidationStatus.ACCEPTED
            if (currentlyAccepted) {
                val allDays = mealPlanDao.getDaysForPlanSync(plan.id)
                val parsedDays = allDays.map { MealJsonCodec.dayEntityToParsed(it) }
                val allFoods = foodDao.getAllFoodItemsSync()
                val allCategories = foodDao.getAllCategoriesSync()
                val validation = validateDaysWithPrevMonth(plan.month, plan.year, parsedDays, allFoods, allCategories)
                val errs = validation.dayErrors[dayEntity.date].orEmpty()
                mealPlanDao.updateDay(
                    dayEntity.copy(
                        validationStatus = if (errs.isEmpty()) DayValidationStatus.VALID else DayValidationStatus.INVALID,
                        validationErrorsJson = MealJsonCodec.encodeStringList(errs)
                    )
                )
            } else {
                mealPlanDao.updateDay(
                    dayEntity.copy(
                        validationStatus = DayValidationStatus.ACCEPTED
                    )
                )
            }
            val updatedDays = mealPlanDao.getDaysForPlanSync(plan.id)
            val hasInvalid = updatedDays.any { it.validationStatus == DayValidationStatus.INVALID }
            mealPlanDao.updateMealPlan(
                plan.copy(
                    status = if (hasInvalid) MealPlanStatus.DRAFT else MealPlanStatus.SAVED,
                    updatedAt = System.currentTimeMillis()
                )
            )
            !currentlyAccepted
        }
    }

    suspend fun updateDayAndRevalidate(dayEntity: MealPlanDayEntity): MealValidationResult {
        return db.withTransaction {
            val plan = mealPlanDao.getMealPlanById(dayEntity.mealPlanId)
                ?: return@withTransaction MealValidationResult(isValid = false)
            val existingDaysBefore = mealPlanDao.getDaysForPlanSync(plan.id)
            val prevTarget = existingDaysBefore.find { it.id == dayEntity.id || it.date == dayEntity.date }
            val onlyLockChanged = prevTarget != null &&
                isSameMealSelections(
                    MealJsonCodec.dayEntityToParsed(prevTarget),
                    MealJsonCodec.dayEntityToParsed(dayEntity)
                )
            val preservedAcceptedDates = existingDaysBefore
                .filter {
                    it.validationStatus == DayValidationStatus.ACCEPTED &&
                        (onlyLockChanged || it.date != dayEntity.date)
                }
                .map { it.date }
                .toSet()

            mealPlanDao.updateDay(dayEntity)
            val allDays = mealPlanDao.getDaysForPlanSync(plan.id)
            val parsedDays = allDays.map { MealJsonCodec.dayEntityToParsed(it) }
            val allFoods = foodDao.getAllFoodItemsSync()
            val allCategories = foodDao.getAllCategoriesSync()

            val (prevM, prevY) = MealCalendarHelper.previousMonthAndYear(plan.month, plan.year)
            val prevPlan = mealPlanDao.getMealPlanForMonthSync(prevM, prevY)
            val prevLastDay = prevPlan?.let { mealPlanDao.getLastDayOfPlanSync(it.id) }
                ?.let { MealJsonCodec.dayEntityToParsed(it) }

            val validation = MealPlanValidator.validatePlan(
                month = plan.month,
                year = plan.year,
                days = parsedDays,
                allFoods = allFoods,
                allCategories = allCategories,
                previousMonthLastDay = prevLastDay
            )

            allDays.forEach { d ->
                val errs = validation.dayErrors[d.date].orEmpty()
                val isAccepted = d.date in preservedAcceptedDates && errs.isNotEmpty()
                val updated = MealJsonCodec.parsedToDayEntity(
                    parsed = MealJsonCodec.dayEntityToParsed(d),
                    mealPlanId = plan.id,
                    existingId = d.id,
                    errors = errs,
                    isAccepted = isAccepted
                )
                mealPlanDao.updateDay(updated)
            }

            val allCleared = validation.missingDates.isEmpty() &&
                (validation.dayErrors.keys - preservedAcceptedDates).isEmpty()
            mealPlanDao.updateMealPlan(
                plan.copy(
                    status = if (allCleared) MealPlanStatus.SAVED else MealPlanStatus.DRAFT,
                    updatedAt = System.currentTimeMillis()
                )
            )
            validation
        }
    }

    suspend fun deleteMealPlan(plan: MealPlanEntity) {
        mealPlanDao.deleteMealPlan(plan)
    }

    private fun mergeLockedDays(
        generated: List<ParsedDayPlan>,
        existingDays: List<ParsedDayPlan>
    ): List<ParsedDayPlan> {
        if (existingDays.isEmpty()) return generated
        val lockedByDate = existingDays.associateBy { it.date }
        return generated.map { day ->
            val old = lockedByDate[day.date] ?: return@map day
            day.copy(
                breakfastBaseItem = if (old.breakfastLocked) old.breakfastBaseItem else day.breakfastBaseItem,
                breakfastItemIds = if (old.breakfastLocked) old.breakfastItemIds else day.breakfastItemIds,
                breakfastLocked = old.breakfastLocked,
                lunchBaseItem = if (old.lunchLocked) old.lunchBaseItem else day.lunchBaseItem,
                lunchVegetableIds = if (old.lunchLocked) old.lunchVegetableIds else day.lunchVegetableIds,
                lunchCurryIds = if (old.lunchLocked) old.lunchCurryIds else day.lunchCurryIds,
                lunchBhortaIds = if (old.lunchLocked) old.lunchBhortaIds else day.lunchBhortaIds,
                lunchDalIncluded = if (old.lunchLocked) old.lunchDalIncluded else day.lunchDalIncluded,
                lunchSaladIds = if (old.lunchLocked) old.lunchSaladIds else day.lunchSaladIds,
                lunchExtraIds = if (old.lunchLocked) old.lunchExtraIds else day.lunchExtraIds,
                lunchLocked = old.lunchLocked,
                mealType = if (old.lunchLocked) old.mealType else day.mealType,
                dinnerBaseItem = if (old.dinnerLocked) old.dinnerBaseItem else day.dinnerBaseItem,
                dinnerItemIds = if (old.dinnerLocked) old.dinnerItemIds else day.dinnerItemIds,
                dinnerLocked = old.dinnerLocked
            )
        }
    }

    private suspend fun persistValidatedPlan(
        month: Int,
        year: Int,
        days: List<ParsedDayPlan>,
        validation: MealValidationResult,
        source: String = MealPlanSource.AI,
        acceptedDates: Set<String> = emptySet()
    ): Long {
        return db.withTransaction {
            val existing = mealPlanDao.getMealPlanForMonthSync(month, year)
            val now = System.currentTimeMillis()
            val allCleared = validation.missingDates.isEmpty() &&
                (validation.dayErrors.keys - acceptedDates).isEmpty()
            val status = if (allCleared) MealPlanStatus.SAVED else MealPlanStatus.DRAFT
            val planId = if (existing != null) {
                mealPlanDao.deleteDaysForPlan(existing.id)
                mealPlanDao.updateMealPlan(
                    existing.copy(
                        status = status,
                        source = source,
                        updatedAt = now
                    )
                )
                existing.id
            } else {
                mealPlanDao.insertMealPlan(
                    MealPlanEntity(
                        month = month,
                        year = year,
                        status = status,
                        source = source,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }

            val dayEntities = days.sortedBy { it.date }.map { d ->
                val errs = validation.dayErrors[d.date].orEmpty()
                val isAccepted = d.date in acceptedDates && errs.isNotEmpty()
                MealJsonCodec.parsedToDayEntity(
                    parsed = d,
                    mealPlanId = planId,
                    errors = errs,
                    isAccepted = isAccepted
                )
            }
            mealPlanDao.insertDays(dayEntities)
            planId
        }
    }

    // --- Grocery List Generation & Persistence ---
    suspend fun generateOrRefreshGroceryList(
        mealPlanId: Long,
        weekNumber: Int, // 0 = full month, 1..5 = week
        servings: Int
    ): GroceryRefreshOutcome {
        val plan = mealPlanDao.getMealPlanById(mealPlanId)
            ?: throw IllegalStateException("Meal plan not found")
        val allDays = mealPlanDao.getDaysForPlanSync(mealPlanId)
        val targetDays = if (weekNumber == 0) {
            allDays
        } else {
            allDays.filter { it.weekNumber == weekNumber }
        }.map { MealJsonCodec.dayEntityToParsed(it) }

        val allFoods = foodDao.getAllFoodItemsSync()
        val recipeIngredients = foodDao.getAllRecipeIngredientsSync()
        val aggregation = GroceryAggregator.aggregate(
            days = targetDays,
            allFoods = allFoods,
            recipeIngredients = recipeIngredients,
            servings = servings
        )

        val startDate = targetDays.minOfOrNull { it.date } ?: ""
        val endDate = targetDays.maxOfOrNull { it.date } ?: ""

        val savedList = db.withTransaction {
            val existingList = groceryListDao.getListForPlanAndWeekSync(mealPlanId, weekNumber)
            val existingItems = existingList?.let { groceryListDao.getItemsForListSync(it.id) }.orEmpty()
            val purchasedByKey = existingItems.associate {
                "${it.itemName.trim().lowercase()}|${it.unit}" to it.isPurchased
            }
            val customItems = existingItems.filter { it.isCustom }

            val listId = if (existingList != null) {
                groceryListDao.updateGroceryList(
                    existingList.copy(
                        startDate = startDate,
                        endDate = endDate,
                        servings = servings
                    )
                )
                groceryListDao.deleteItemsForList(existingList.id)
                existingList.id
            } else {
                groceryListDao.insertGroceryList(
                    GroceryListEntity(
                        mealPlanId = mealPlanId,
                        weekNumber = weekNumber,
                        startDate = startDate,
                        endDate = endDate,
                        isMonthlyList = weekNumber == 0,
                        servings = servings
                    )
                )
            }

            val generatedEntities = aggregation.items.map { line ->
                val wasPurchased = purchasedByKey["${line.itemName.trim().lowercase()}|${line.unit}"] ?: false
                GroceryListItemEntity(
                    groceryListId = listId,
                    ingredientId = line.ingredientId,
                    itemName = line.itemName,
                    categoryName = line.categoryName,
                    quantity = line.quantity,
                    unit = line.unit,
                    isPurchased = wasPurchased,
                    isCustom = false
                )
            }
            val preservedCustom = customItems.map { it.copy(id = 0, groceryListId = listId) }
            groceryListDao.insertGroceryItems(generatedEntities + preservedCustom)
            groceryListDao.getListForPlanAndWeekSync(mealPlanId, weekNumber)!!
        }

        return GroceryRefreshOutcome(
            list = savedList,
            missingRecipeDishes = aggregation.missingRecipeDishes
        )
    }

    suspend fun toggleGroceryItemPurchased(item: GroceryListItemEntity) {
        groceryListDao.updateGroceryItem(item.copy(isPurchased = !item.isPurchased))
    }

    suspend fun updateGroceryItemQuantity(item: GroceryListItemEntity, newQty: Double) {
        if (newQty <= 0.0) return
        groceryListDao.updateGroceryItem(item.copy(quantity = newQty))
    }

    suspend fun addCustomGroceryItem(
        groceryListId: Long,
        name: String,
        category: String,
        quantity: Double,
        unit: String
    ) {
        if (name.isBlank() || quantity <= 0.0) return
        groceryListDao.insertGroceryItem(
            GroceryListItemEntity(
                groceryListId = groceryListId,
                ingredientId = null,
                itemName = name.trim(),
                categoryName = category.ifBlank { "অতিরিক্ত" },
                quantity = quantity,
                unit = unit.ifBlank { "পিস" },
                isPurchased = false,
                isCustom = true
            )
        )
    }

    suspend fun deleteGroceryItem(item: GroceryListItemEntity) {
        groceryListDao.deleteGroceryItem(item)
    }

    suspend fun resetPurchasedStatus(groceryListId: Long) {
        groceryListDao.resetPurchasedForList(groceryListId)
    }

    // --- Integration with Existing Bazar Module ---
    suspend fun previewBazarTransfer(groceryListId: Long, bazarMonthKey: String): BazarTransferPlan {
        val groceryItems = groceryListDao.getItemsForListSync(groceryListId)
        val bazarItems = bazarItemDao.getItemsForMonthSync(bazarMonthKey)
        return BazarTransferPlanner.buildTransferPlan(groceryItems, bazarItems)
    }

    suspend fun executeBazarTransfer(
        groceryListId: Long,
        bazarMonthKey: String,
        updateExistingQuantities: Boolean
    ): BazarTransferSummary {
        return db.withTransaction {
            val groceryItems = groceryListDao.getItemsForListSync(groceryListId)
            val bazarItems = bazarItemDao.getItemsForMonthSync(bazarMonthKey)
            val bazarCategories = bazarCategoryDao.getCategoriesSync()
            val plan = BazarTransferPlanner.buildTransferPlan(groceryItems, bazarItems)

            val defaultCategoryId = bazarCategories.lastOrNull()?.id ?: 1L
            var sortOrder = (bazarItems.maxOfOrNull { it.sortOrder } ?: 0) + 1

            val newItems = plan.itemsToInsert.map { (gItem, targetUnit) ->
                val catId = bazarCategories.find {
                    it.name.contains(gItem.categoryName, ignoreCase = true) ||
                        gItem.categoryName.contains(it.name, ignoreCase = true)
                }?.id ?: defaultCategoryId
                val convertedQty = GroceryAggregator.convertBetweenCompatibleUnits(
                    gItem.quantity,
                    gItem.unit,
                    targetUnit
                ) ?: gItem.quantity

                ItemEntity(
                    monthKey = bazarMonthKey,
                    categoryId = catId,
                    name = gItem.itemName,
                    buyQty = convertedQty,
                    buyUnit = targetUnit,
                    rate = 0.0,
                    refQty = 1.0,
                    refUnit = targetUnit,
                    estimated = 0.0,
                    actualPrice = null,
                    done = false,
                    disabled = false,
                    sortOrder = sortOrder++
                )
            }
            if (newItems.isNotEmpty()) {
                bazarItemDao.insertItems(newItems)
            }

            var updatedCount = 0
            if (updateExistingQuantities) {
                for ((existingItem, addedQty, _) in plan.itemsToUpdate) {
                    val newBuyQty = Math.round((existingItem.buyQty + addedQty) * 1000.0) / 1000.0
                    val purchases = bazarPurchaseDao.getPurchasesForItemSync(existingItem.id)
                    val newEst = PriceCalculator.calculateEffectiveMonthlyCost(
                        currentRate = existingItem.rate,
                        buyQty = newBuyQty,
                        buyUnit = existingItem.buyUnit,
                        purchases = purchases.map { it.qty to it.price }
                    )
                    bazarItemDao.updateItem(
                        existingItem.copy(
                            buyQty = newBuyQty,
                            estimated = newEst,
                            done = false
                        )
                    )
                    updatedCount++
                }
            }

            BazarTransferSummary(
                insertedCount = newItems.size,
                updatedCount = updatedCount,
                skippedIncompatibleCount = plan.incompatibleMatches.size
            )
        }
    }
}
