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
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                AmarBazarApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun AmarBazarApp(viewModel: BazarViewModel) {
    var currentTab by remember { mutableStateOf(BottomTab.DASHBOARD) }

    val currentMonthKey by viewModel.currentMonthKey.collectAsState()
    val isViewingHistoryMonth by viewModel.isViewingHistoryMonth.collectAsState()
    val currentMonthEntity by viewModel.currentMonthEntity.collectAsState()
    val categories by viewModel.allCategories.collectAsState()
    val allMonths by viewModel.allMonths.collectAsState()
    val items by viewModel.currentMonthItems.collectAsState()
    val extras by viewModel.currentMonthExtras.collectAsState()
    val purchases by viewModel.currentMonthPurchases.collectAsState()

    val coroutineScope = rememberCoroutineScope()

    // Sheet states
    var showBudgetSheet by remember { mutableStateOf(false) }
    var itemToEdit by remember { mutableStateOf<ItemEntity?>(null) }
    var itemToRecordPurchase by remember { mutableStateOf<ItemEntity?>(null) }
    var showNewItemSheet by remember { mutableStateOf(false) }
    var showExtraSheet by remember { mutableStateOf(false) }
    var showNewCategorySheet by remember { mutableStateOf(false) }
    var categoryToEdit by remember { mutableStateOf<CategoryEntity?>(null) }
    var canDeleteCategoryState by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    // Handle system back navigation: return to History if viewing a history month, or Dashboard tab
    BackHandler(enabled = isViewingHistoryMonth || currentTab != BottomTab.DASHBOARD) {
        if (isViewingHistoryMonth) {
            viewModel.resetToCurrentMonth()
            currentTab = BottomTab.HISTORY
        } else {
            currentTab = BottomTab.DASHBOARD
        }
    }

    // Header title per tab
    val screenTitle = when (currentTab) {
        BottomTab.DASHBOARD -> "ড্যাশবোর্ড"
        BottomTab.LIST -> "বাজারের তালিকা"
        BottomTab.EXTRA -> "অতিরিক্ত"
        BottomTab.UNIT -> "ইউনিট প্রাইস"
        BottomTab.HISTORY -> "ইতিহাস"
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(BazarTheme.colors.bg),
        containerColor = BazarTheme.colors.bg,
        topBar = {
            Column(modifier = Modifier.statusBarsPadding()) {
                AppHeader(
                    title = screenTitle,
                    currentMonthKey = currentMonthKey,
                    showMonthSwitcher = currentTab != BottomTab.HISTORY,
                    showSettingsIcon = currentTab == BottomTab.DASHBOARD,
                    onPreviousMonth = { viewModel.goToPreviousMonth() },
                    onNextMonth = { viewModel.goToNextMonth() },
                    onSettingsClick = { showSettingsDialog = true }
                )
            }
        },
        bottomBar = {
            AppBottomBar(
                currentTab = currentTab,
                onTabSelected = { selectedTab ->
                    // Always show the current month when user taps a main tab
                    if (selectedTab != BottomTab.HISTORY && isViewingHistoryMonth) {
                        viewModel.resetToCurrentMonth()
                    }
                    currentTab = selectedTab
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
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
