package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.model.CategoryEntity
import com.example.data.model.ExtraExpenseEntity
import com.example.data.model.ItemEntity
import com.example.data.model.ItemPurchaseEntity
import com.example.data.model.MonthEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.BazarRepository
import com.example.domain.BengaliFormatter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BazarViewModel(application: Application) : AndroidViewModel(application) {

    val repository: BazarRepository
    private val preferencesRepository: UserPreferencesRepository

    val realCurrentMonthKey: String

    private val _currentMonthKey = MutableStateFlow("")
    val currentMonthKey: StateFlow<String> = _currentMonthKey.asStateFlow()

    init {
        val db = AppDatabase.getDatabase(application)
        repository = BazarRepository(db)
        preferencesRepository = UserPreferencesRepository(application)
        realCurrentMonthKey = preferencesRepository.getDefaultCurrentMonthKey()

        _currentMonthKey.value = realCurrentMonthKey
        viewModelScope.launch {
            repository.ensureMonthExists(realCurrentMonthKey)
        }
    }

    val allCategories: StateFlow<List<CategoryEntity>> = repository.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMonths: StateFlow<List<MonthEntity>> = repository.getAllMonths()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentMonthEntity: StateFlow<MonthEntity?> = _currentMonthKey
        .flatMapLatest { key -> repository.getMonth(key) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentMonthItems: StateFlow<List<ItemEntity>> = _currentMonthKey
        .flatMapLatest { key -> repository.getItemsForMonth(key) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentMonthExtras: StateFlow<List<ExtraExpenseEntity>> = _currentMonthKey
        .flatMapLatest { key -> repository.getExtrasForMonth(key) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentMonthPurchases: StateFlow<List<ItemPurchaseEntity>> = _currentMonthKey
        .flatMapLatest { key -> repository.getPurchasesForMonth(key) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isViewingHistoryMonth: StateFlow<Boolean> = _currentMonthKey
        .map { it != realCurrentMonthKey }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun resetToCurrentMonth() {
        if (_currentMonthKey.value != realCurrentMonthKey) {
            selectMonth(realCurrentMonthKey)
        }
    }

    fun selectMonth(monthKey: String) {
        viewModelScope.launch {
            repository.ensureMonthExists(monthKey)
            _currentMonthKey.value = monthKey
            preferencesRepository.setCurrentMonthKey(monthKey)
        }
    }

    fun goToPreviousMonth() {
        val prev = BengaliFormatter.previousMonthKey(_currentMonthKey.value)
        selectMonth(prev)
    }

    fun goToNextMonth() {
        val next = BengaliFormatter.nextMonthKey(_currentMonthKey.value)
        selectMonth(next)
    }

    fun updateBudget(budget: Double) {
        viewModelScope.launch {
            repository.updateBudget(_currentMonthKey.value, budget)
        }
    }

    fun toggleItemDone(item: ItemEntity) {
        viewModelScope.launch {
            repository.toggleItemDone(item)
        }
    }

    fun toggleItemDisabled(item: ItemEntity) {
        viewModelScope.launch {
            repository.toggleItemDisabled(item)
        }
    }

    fun saveItem(item: ItemEntity) {
        viewModelScope.launch {
            repository.saveItem(item)
        }
    }

    fun deleteItem(item: ItemEntity) {
        viewModelScope.launch {
            repository.deleteItem(item)
        }
    }

    fun insertNewItem(
        categoryId: Long,
        name: String,
        unit: String,
        pricePerUnit: Double,
        buyQty: Double
    ) {
        viewModelScope.launch {
            repository.insertNewItem(
                monthKey = _currentMonthKey.value,
                categoryId = categoryId,
                name = name,
                unit = unit,
                pricePerUnit = pricePerUnit,
                buyQty = buyQty
            )
        }
    }

    fun updateUnitPrice(
        item: ItemEntity,
        newPrice: Double,
        newRefQty: Double,
        newRefUnit: String,
        newBuyUnit: String = item.buyUnit,
        newBuyQty: Double = item.buyQty
    ) {
        viewModelScope.launch {
            repository.updateUnitPrice(item, newPrice, newRefQty, newRefUnit, newBuyUnit, newBuyQty)
        }
    }

    fun addPurchase(
        itemId: Long,
        qty: Double,
        price: Double,
        date: String,
        note: String = ""
    ) {
        viewModelScope.launch {
            repository.addPurchase(
                itemId = itemId,
                monthKey = _currentMonthKey.value,
                qty = qty,
                price = price,
                date = date,
                note = note
            )
        }
    }

    fun deletePurchase(purchase: ItemPurchaseEntity) {
        viewModelScope.launch {
            repository.deletePurchase(purchase)
        }
    }

    fun addExtraExpense(title: String, amount: Double, date: String) {
        viewModelScope.launch {
            repository.addExtra(_currentMonthKey.value, title, amount, date)
        }
    }

    fun deleteExtraExpense(extra: ExtraExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExtra(extra)
        }
    }

    fun addCategory(name: String, emoji: String) {
        viewModelScope.launch {
            repository.addCategory(name, emoji)
        }
    }

    fun updateCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.updateCategory(category)
        }
    }

    suspend fun canDeleteCategory(categoryId: Long): Boolean {
        return repository.canDeleteCategory(categoryId)
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.deleteCategory(category)
        }
    }
}
