package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.data.model.CategoryEntity
import com.example.data.model.ItemEntity
import com.example.meal.data.model.AiConnectionStatus
import com.example.meal.ui.AiConfigScreen
import com.example.meal.ui.AppSection
import com.example.meal.ui.FoodManagementScreen
import com.example.meal.ui.GroceryListScreen
import com.example.meal.ui.MealDashboardScreen
import com.example.meal.ui.MealDrawerContent
import com.example.meal.ui.MealListScreen
import com.example.meal.ui.MealListTab
import com.example.meal.ui.MealPlanScreen
import com.example.meal.ui.MealPlannerMode
import com.example.meal.ui.MealSubsection
import com.example.meal.ui.MealViewModel
import com.example.ui.BazarViewModel
import com.example.ui.components.AppBottomBar
import com.example.ui.components.AppHeader
import com.example.ui.components.BottomTab
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.extra.ExtraExpenseScreen
import com.example.ui.history.HistoryScreen
import com.example.ui.list.ShoppingListScreen
import com.example.ui.settings.SettingsDialog
import com.example.ui.sheets.BudgetSheet
import com.example.ui.sheets.EditCategorySheet
import com.example.ui.sheets.ExtraExpenseSheet
import com.example.ui.sheets.ItemEditSheet
import com.example.ui.sheets.NewCategorySheet
import com.example.ui.sheets.NewItemSheet
import com.example.ui.sheets.RecordPurchaseSheet
import com.example.ui.theme.BazarTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.unit.UnitPriceScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: BazarViewModel by viewModels()
    private val mealViewModel: MealViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                AmarBazarApp(
                    viewModel = viewModel,
                    mealViewModel = mealViewModel
                )
            }
        }
    }
}

@Composable
fun AmarBazarApp(
    viewModel: BazarViewModel,
    mealViewModel: MealViewModel
) {
    var currentSection by remember { mutableStateOf(AppSection.BAZAR) }
    var currentMealSubsection by remember { mutableStateOf(MealSubsection.DASHBOARD) }
    var currentTab by remember { mutableStateOf(BottomTab.DASHBOARD) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val currentMonthKey by viewModel.currentMonthKey.collectAsState()
    val isViewingHistoryMonth by viewModel.isViewingHistoryMonth.collectAsState()
    val currentMonthEntity by viewModel.currentMonthEntity.collectAsState()
    val categories by viewModel.allCategories.collectAsState()
    val allMonths by viewModel.allMonths.collectAsState()
    val items by viewModel.currentMonthItems.collectAsState()
    val extras by viewModel.currentMonthExtras.collectAsState()
    val purchases by viewModel.currentMonthPurchases.collectAsState()

    // Meal states
    val mealMonth by mealViewModel.selectedMonth.collectAsState()
    val mealYear by mealViewModel.selectedYear.collectAsState()
    val foodCategories by mealViewModel.allFoodCategories.collectAsState()
    val foodItems by mealViewModel.allFoodItems.collectAsState()
    val recipeIngredients by mealViewModel.allRecipeIngredients.collectAsState()
    val allIngredients by mealViewModel.allIngredients.collectAsState()
    val allSavedMealPlans by mealViewModel.allMealPlans.collectAsState()
    val currentMealPlan by mealViewModel.selectedMonthPlan.collectAsState()
    val mealPlanDays by mealViewModel.selectedPlanDays.collectAsState()
    val aiConfig by mealViewModel.aiConfig.collectAsState()
    val aiUiState by mealViewModel.aiUiState.collectAsState()
    val generationState by mealViewModel.generationState.collectAsState()
    val groceryUiState by mealViewModel.groceryUiState.collectAsState()
    val groceryItems by mealViewModel.activeGroceryItems.collectAsState()
    val curryFishMappings by mealViewModel.curryFishMappings.collectAsState()
    val offlineSettings by mealViewModel.offlineSettings.collectAsState()
    val offlineState by mealViewModel.offlineState.collectAsState()
    var initialPlannerMode by remember { mutableStateOf(MealPlannerMode.OFFLINE) }
    var activeMealListTab by remember { mutableStateOf(MealListTab.OFFLINE) }

    LaunchedEffect(mealViewModel) {
        mealViewModel.navigateToMealListEvents.collect { targetTab ->
            activeMealListTab = targetTab
            currentSection = AppSection.MEAL
            currentMealSubsection = MealSubsection.MEAL_LIST
        }
    }

    LaunchedEffect(generationState.pendingReview) {
        if (generationState.pendingReview != null && currentMealSubsection == MealSubsection.MEAL_LIST) {
            initialPlannerMode = MealPlannerMode.AI
            currentMealSubsection = MealSubsection.MEAL_PLANS
        }
    }

    val coroutineScope = rememberCoroutineScope()

    // Bazar sheet states
    var showBudgetSheet by remember { mutableStateOf(false) }
    var itemToEdit by remember { mutableStateOf<ItemEntity?>(null) }
    var itemToRecordPurchase by remember { mutableStateOf<ItemEntity?>(null) }
    var showNewItemSheet by remember { mutableStateOf(false) }
    var showExtraSheet by remember { mutableStateOf(false) }
    var showNewCategorySheet by remember { mutableStateOf(false) }
    var categoryToEdit by remember { mutableStateOf<CategoryEntity?>(null) }
    var canDeleteCategoryState by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    // Back handling across drawer, Meal subsections, History, and Bazar tabs
    BackHandler(
        enabled = drawerState.isOpen ||
            currentSection == AppSection.MEAL ||
            isViewingHistoryMonth ||
            currentTab != BottomTab.DASHBOARD
    ) {
        when {
            drawerState.isOpen -> coroutineScope.launch { drawerState.close() }
            currentSection == AppSection.MEAL -> {
                if (currentMealSubsection != MealSubsection.DASHBOARD) {
                    currentMealSubsection = MealSubsection.DASHBOARD
                } else {
                    currentSection = AppSection.BAZAR
                }
            }
            isViewingHistoryMonth -> {
                viewModel.resetToCurrentMonth()
                currentTab = BottomTab.HISTORY
            }
            else -> currentTab = BottomTab.DASHBOARD
        }
    }

    val screenTitle = if (currentSection == AppSection.BAZAR) {
        when (currentTab) {
            BottomTab.DASHBOARD -> "ড্যাশবোর্ড"
            BottomTab.LIST -> "বাজারের তালিকা"
            BottomTab.EXTRA -> "অতিরিক্ত"
            BottomTab.UNIT -> "ইউনিট প্রাইস"
            BottomTab.HISTORY -> "ইতিহাস"
        }
    } else {
        currentMealSubsection.title
    }

    val headerMonthKey = if (currentSection == AppSection.BAZAR) {
        currentMonthKey
    } else {
        String.format("%04d-%02d", mealYear, mealMonth)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            MealDrawerContent(
                currentSection = currentSection,
                currentMealSubsection = currentMealSubsection,
                aiVerified = aiConfig?.lastConnectionStatus == AiConnectionStatus.VERIFIED,
                onSelectBazar = {
                    currentSection = AppSection.BAZAR
                    coroutineScope.launch { drawerState.close() }
                },
                onSelectMealSubsection = { sub ->
                    if (sub == MealSubsection.MEAL_LIST && offlineState.plan.isEmpty() && mealPlanDays.isNotEmpty()) {
                        activeMealListTab = MealListTab.SAVED_MONTHLY
                    }
                    currentSection = AppSection.MEAL
                    currentMealSubsection = sub
                    coroutineScope.launch { drawerState.close() }
                }
            )
        }
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(BazarTheme.colors.bg),
            containerColor = BazarTheme.colors.bg,
            topBar = {
                Column(modifier = Modifier.statusBarsPadding()) {
                    AppHeader(
                        title = screenTitle,
                        currentMonthKey = headerMonthKey,
                        showMonthSwitcher = if (currentSection == AppSection.BAZAR) {
                            currentTab != BottomTab.HISTORY
                        } else {
                            currentMealSubsection == MealSubsection.MEAL_PLANS ||
                                currentMealSubsection == MealSubsection.MEAL_LIST ||
                                currentMealSubsection == MealSubsection.GROCERY_LISTS
                        },
                        showSettingsIcon = currentSection == AppSection.BAZAR && currentTab == BottomTab.DASHBOARD,
                        titleEmoji = if (currentSection == AppSection.BAZAR) "🛒" else "🍽️",
                        onMenuClick = { coroutineScope.launch { drawerState.open() } },
                        onPreviousMonth = { viewModel.goToPreviousMonth() },
                        onNextMonth = { viewModel.goToNextMonth() },
                        onSettingsClick = { showSettingsDialog = true }
                    )
                }
            },
            bottomBar = {
                if (currentSection == AppSection.BAZAR) {
                    AppBottomBar(
                        currentTab = currentTab,
                        onTabSelected = { selectedTab ->
                            if (selectedTab != BottomTab.HISTORY && isViewingHistoryMonth) {
                                viewModel.resetToCurrentMonth()
                            }
                            currentTab = selectedTab
                        }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                if (currentSection == AppSection.BAZAR) {
                    when (currentTab) {
                        BottomTab.DASHBOARD -> {
                            DashboardScreen(
                                currentMonthKey = currentMonthKey,
                                monthEntity = currentMonthEntity,
                                categories = categories,
                                items = items,
                                extras = extras,
                                purchases = purchases,
                                onOpenBudgetSheet = { showBudgetSheet = true },
                                onNavigateToExtras = { currentTab = BottomTab.EXTRA }
                            )
                        }

                        BottomTab.LIST -> {
                            ShoppingListScreen(
                                categories = categories,
                                items = items,
                                purchases = purchases,
                                isHistoryView = isViewingHistoryMonth,
                                currentMonthKey = currentMonthKey,
                                onReturnToCurrentMonth = { viewModel.resetToCurrentMonth() },
                                onToggleDone = { viewModel.toggleItemDone(it) },
                                onToggleDisabled = { viewModel.toggleItemDisabled(it) },
                                onItemClick = { itemToEdit = it },
                                onRecordPurchaseClick = { itemToRecordPurchase = it },
                                onEditCategoryClick = { cat ->
                                    coroutineScope.launch {
                                        canDeleteCategoryState = viewModel.canDeleteCategory(cat.id)
                                        categoryToEdit = cat
                                    }
                                },
                                onNewCategoryClick = { showNewCategorySheet = true },
                                onNewItemClick = { showNewItemSheet = true }
                            )
                        }

                        BottomTab.EXTRA -> {
                            ExtraExpenseScreen(
                                extras = extras,
                                onDeleteExtra = { viewModel.deleteExtraExpense(it) },
                                onAddExtraClick = { showExtraSheet = true }
                            )
                        }

                        BottomTab.UNIT -> {
                            UnitPriceScreen(
                                categories = categories,
                                items = items,
                                purchases = purchases,
                                onUpdateItemPrice = { item, newPrice, newRefQty, newRefUnit, newBuyUnit, newBuyQty ->
                                    viewModel.updateUnitPrice(item, newPrice, newRefQty, newRefUnit, newBuyUnit, newBuyQty)
                                }
                            )
                        }

                        BottomTab.HISTORY -> {
                            HistoryScreen(
                                months = allMonths,
                                repository = viewModel.repository,
                                onSelectMonth = { monthKey ->
                                    viewModel.selectMonth(monthKey)
                                    currentTab = BottomTab.LIST
                                }
                            )
                        }
                    }
                } else {
                    when (currentMealSubsection) {
                        MealSubsection.DASHBOARD -> {
                            MealDashboardScreen(
                                selectedMonth = mealMonth,
                                selectedYear = mealYear,
                                currentPlan = currentMealPlan,
                                planDays = mealPlanDays,
                                categories = foodCategories,
                                foods = foodItems,
                                aiConfig = aiConfig,
                                onNavigateTo = { sub ->
                                    if (sub == MealSubsection.MEAL_PLANS) {
                                        initialPlannerMode = MealPlannerMode.AI
                                    } else if (sub == MealSubsection.MEAL_LIST && offlineState.plan.isEmpty() && mealPlanDays.isNotEmpty()) {
                                        activeMealListTab = MealListTab.SAVED_MONTHLY
                                    }
                                    currentMealSubsection = sub
                                },
                                onGeneratePlanClick = {
                                    initialPlannerMode = MealPlannerMode.AI
                                    mealViewModel.generateMonthlyPlan(true)
                                },
                                onOpenOfflinePlannerClick = {
                                    initialPlannerMode = MealPlannerMode.OFFLINE
                                    currentMealSubsection = MealSubsection.MEAL_PLANS
                                }
                            )
                        }

                        MealSubsection.FOOD_ITEMS -> {
                            FoodManagementScreen(
                                categories = foodCategories,
                                foods = foodItems,
                                recipeIngredients = recipeIngredients,
                                ingredients = allIngredients,
                                bazarCategories = categories,
                                bazarItems = items,
                                curryFishMappings = curryFishMappings,
                                onAddCategory = { n, d, s -> mealViewModel.addCategory(n, d, s) },
                                onRenameCategory = { c, n, d -> mealViewModel.renameCategory(c, n, d) },
                                onDeleteCategory = { c -> mealViewModel.deleteCategory(c, force = true) },
                                onAddFood = { mealViewModel.addFoodItem(it) },
                                onUpdateFood = { mealViewModel.updateFoodItem(it) },
                                onDeleteFood = { mealViewModel.deleteFoodItem(it) },
                                onToggleFoodActive = { mealViewModel.toggleFoodActive(it) },
                                onSetAllFoodsActive = { active -> mealViewModel.setAllFoodsActive(active) },
                                onUpdateCurryFishMapping = { cId, fishIds ->
                                    mealViewModel.updateCurryFishMapping(cId, fishIds)
                                },
                                onAddIngredientToFood = { id, n, cat, q, u ->
                                    mealViewModel.addIngredientToFood(id, n, cat, q, u)
                                },
                                onUpdateIngredient = { relId, fId, iId, q, u ->
                                    mealViewModel.updateFoodIngredient(relId, fId, iId, q, u)
                                },
                                onDeleteIngredient = { relId -> mealViewModel.deleteFoodIngredient(relId) },
                                onAddMasterIngredient = { n, cat, unit ->
                                    mealViewModel.addMasterIngredient(n, cat, unit)
                                },
                                onUpdateMasterIngredient = { ing -> mealViewModel.updateMasterIngredient(ing) },
                                onDeleteMasterIngredient = { ing -> mealViewModel.deleteMasterIngredient(ing) }
                            )
                        }

                        MealSubsection.MEAL_PLANS -> {
                            MealPlanScreen(
                                selectedMonth = mealMonth,
                                selectedYear = mealYear,
                                allSavedPlans = allSavedMealPlans,
                                currentPlan = currentMealPlan,
                                planDays = mealPlanDays,
                                foods = foodItems,
                                aiConfig = aiConfig,
                                generationState = generationState,
                                offlineSettings = offlineSettings,
                                offlineState = offlineState,
                                initialPlannerMode = initialPlannerMode,
                                onSelectMonthYear = { m, y -> mealViewModel.setMonthYear(m, y) },
                                onGenerateMonthlyPlan = { preserve -> mealViewModel.generateMonthlyPlan(preserve) },
                                onDeletePlan = { mealViewModel.deleteSelectedPlan() },
                                onKeepPendingPlan = { mealViewModel.keepPendingPlan() },
                                onDiscardPendingPlan = { mealViewModel.discardPendingPlan() },
                                onRetryFixPendingPlan = { mealViewModel.retryFixPendingPlan() },
                                onRegeneratePendingDay = { date -> mealViewModel.regeneratePendingDay(date) },
                                onAcceptPendingDay = { date -> mealViewModel.acceptPendingDay(date) },
                                onClearMessages = { mealViewModel.clearGenerationMessages() },
                                onNavigateToAiConfig = { currentMealSubsection = MealSubsection.AI_CONFIG },
                                onNavigateToMealList = { tab ->
                                    activeMealListTab = tab
                                    currentMealSubsection = MealSubsection.MEAL_LIST
                                },
                                onUpdateOfflineSettings = { mealViewModel.updateOfflineSettings(it) },
                                onGenerateOfflinePlan = { mealViewModel.generateOfflineMealPlan(it) },
                                onCancelOfflineGeneration = { mealViewModel.cancelOfflineGeneration() },
                                onResetOfflinePlan = { mealViewModel.resetOfflinePlan() }
                            )
                        }

                        MealSubsection.MEAL_LIST -> {
                            MealListScreen(
                                activeTab = activeMealListTab,
                                onSelectTab = { activeMealListTab = it },
                                selectedMonth = mealMonth,
                                selectedYear = mealYear,
                                allSavedPlans = allSavedMealPlans,
                                currentPlan = currentMealPlan,
                                planDays = mealPlanDays,
                                categories = foodCategories,
                                foods = foodItems,
                                aiConfig = aiConfig,
                                generationState = generationState,
                                offlineSettings = offlineSettings,
                                offlineState = offlineState,
                                onSelectMonthYear = { m, y -> mealViewModel.setMonthYear(m, y) },
                                onRegenerateWeek = { w -> mealViewModel.regenerateWeek(w) },
                                onUpdateDayManual = { mealViewModel.updateDayManual(it) },
                                onDeletePlan = { mealViewModel.deleteSelectedPlan() },
                                onRegenerateSavedDay = { date -> mealViewModel.regenerateSavedDay(date) },
                                onAcceptSavedDay = { day -> mealViewModel.acceptSavedDay(day) },
                                onClearMessages = { mealViewModel.clearGenerationMessages() },
                                onOpenGroceryForWeek = { w ->
                                    mealViewModel.selectGroceryWeek(w)
                                    currentMealSubsection = MealSubsection.GROCERY_LISTS
                                },
                                onRevalidateOfflinePlan = { mealViewModel.revalidateOfflinePlan() },
                                onResetOfflinePlan = { mealViewModel.resetOfflinePlan() },
                                onSelectOfflineWeek = { mealViewModel.selectOfflineWeek(it) },
                                onSaveOfflinePlanToMonthlyDb = { mealViewModel.saveOfflinePlanToMonthlyDb() },
                                onOpenPlanner = { mode ->
                                    initialPlannerMode = mode
                                    currentMealSubsection = MealSubsection.MEAL_PLANS
                                }
                            )
                        }

                        MealSubsection.GROCERY_LISTS -> {
                            GroceryListScreen(
                                selectedMonth = mealMonth,
                                selectedYear = mealYear,
                                currentPlan = currentMealPlan,
                                groceryUiState = groceryUiState,
                                groceryItems = groceryItems,
                                recipeIngredients = recipeIngredients,
                                availableIngredients = allIngredients,
                                bazarCategories = categories,
                                bazarItems = items,
                                onSelectWeek = { mealViewModel.selectGroceryWeek(it) },
                                onChangeServings = { mealViewModel.setServings(it) },
                                onRefreshList = { mealViewModel.refreshGroceryList() },
                                onTogglePurchased = { mealViewModel.toggleGroceryPurchased(it) },
                                onUpdateQty = { item, q -> mealViewModel.updateGroceryQty(item, q) },
                                onAddCustomItem = { n, c, q, u -> mealViewModel.addCustomGroceryItem(n, c, q, u) },
                                onDeleteItem = { mealViewModel.deleteGroceryItem(it) },
                                onResetPurchased = { mealViewModel.resetPurchased() },
                                onPrepareBazarTransfer = { mealViewModel.prepareBazarTransferPreview() },
                                onConfirmBazarTransfer = { mealViewModel.confirmBazarTransfer(it) },
                                onDismissBazarTransfer = { mealViewModel.dismissBazarTransferPreview() },
                                onAddIngredientToFood = { id, n, c, q, u ->
                                    mealViewModel.addIngredientToFood(id, n, c, q, u)
                                },
                                onUpdateFoodIngredient = { rId, fId, iId, q, u ->
                                    mealViewModel.updateFoodIngredient(rId, fId, iId, q, u)
                                },
                                onDeleteFoodIngredient = { rId -> mealViewModel.deleteFoodIngredient(rId) },
                                onNavigateToMealPlan = { currentMealSubsection = MealSubsection.MEAL_PLANS }
                            )
                        }

                        MealSubsection.AI_CONFIG -> {
                            AiConfigScreen(
                                aiUiState = aiUiState,
                                aiConfig = aiConfig,
                                onApiKeyChange = { mealViewModel.onApiKeyChanged(it) },
                                onModelSelect = { mealViewModel.onModelSelected(it) },
                                onFetchModels = { mealViewModel.fetchAvailableModels() },
                                onTestConnection = { mealViewModel.testAiConnection() },
                                onSaveConfig = { mealViewModel.saveAiConfiguration() }
                            )
                        }
                    }
                }
            }
        }
    }

    // Sheets & Dialogs
    if (showBudgetSheet) {
        BudgetSheet(
            currentBudget = currentMonthEntity?.budget ?: 20000.0,
            onDismiss = { showBudgetSheet = false },
            onSave = {
                viewModel.updateBudget(it)
                showBudgetSheet = false
            }
        )
    }

    if (itemToEdit != null) {
        val latestItemToEdit = items.find { it.id == itemToEdit!!.id } ?: itemToEdit!!
        val itemPurchases = purchases.filter { it.itemId == latestItemToEdit.id }
        ItemEditSheet(
            item = latestItemToEdit,
            categories = categories,
            purchases = itemPurchases,
            onOpenRecordPurchase = {
                itemToEdit = null
                itemToRecordPurchase = latestItemToEdit
            },
            onDismiss = { itemToEdit = null },
            onSave = {
                viewModel.saveItem(it)
                itemToEdit = null
            },
            onDelete = {
                viewModel.deleteItem(it)
                itemToEdit = null
            }
        )
    }

    if (itemToRecordPurchase != null) {
        val latestItemToRecord = items.find { it.id == itemToRecordPurchase!!.id } ?: itemToRecordPurchase!!
        val itemPurchases = purchases.filter { it.itemId == latestItemToRecord.id }
        RecordPurchaseSheet(
            item = latestItemToRecord,
            purchases = itemPurchases,
            onDismiss = { itemToRecordPurchase = null },
            onSavePurchase = { qty, price, date, note ->
                viewModel.addPurchase(
                    itemId = latestItemToRecord.id,
                    qty = qty,
                    price = price,
                    date = date,
                    note = note
                )
                itemToRecordPurchase = null
            },
            onDeletePurchase = { purchase ->
                viewModel.deletePurchase(purchase)
            }
        )
    }

    if (showNewItemSheet) {
        NewItemSheet(
            categories = categories,
            onDismiss = { showNewItemSheet = false },
            onSave = { catId, name, unit, pricePerUnit, buyQty ->
                viewModel.insertNewItem(catId, name, unit, pricePerUnit, buyQty)
                showNewItemSheet = false
            }
        )
    }

    if (showExtraSheet) {
        ExtraExpenseSheet(
            onDismiss = { showExtraSheet = false },
            onSave = { title, amount, date ->
                viewModel.addExtraExpense(title, amount, date)
                showExtraSheet = false
            }
        )
    }

    if (showNewCategorySheet) {
        NewCategorySheet(
            onDismiss = { showNewCategorySheet = false },
            onSave = { name, emoji ->
                viewModel.addCategory(name, emoji)
                showNewCategorySheet = false
            }
        )
    }

    if (categoryToEdit != null) {
        EditCategorySheet(
            category = categoryToEdit!!,
            canDelete = canDeleteCategoryState,
            onDismiss = { categoryToEdit = null },
            onSave = {
                viewModel.updateCategory(it)
                categoryToEdit = null
            },
            onDelete = {
                viewModel.deleteCategory(it)
                categoryToEdit = null
            }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            repository = viewModel.repository,
            onDismiss = { showSettingsDialog = false }
        )
    }
}
