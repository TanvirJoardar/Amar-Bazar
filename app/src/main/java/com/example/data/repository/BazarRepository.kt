package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.db.AppDatabase
import com.example.data.model.CategoryEntity
import com.example.data.model.ExtraExpenseEntity
import com.example.data.model.ItemEntity
import com.example.data.model.ItemPurchaseEntity
import com.example.data.model.MonthEntity
import com.example.domain.PriceCalculator
import com.example.domain.UnitType
import kotlinx.coroutines.flow.Flow

class BazarRepository(private val db: AppDatabase) {

    private val categoryDao = db.categoryDao()
    private val monthDao = db.monthDao()
    private val itemDao = db.itemDao()
    private val extraDao = db.extraExpenseDao()
    private val purchaseDao = db.itemPurchaseDao()

    fun getAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAllCategories()

    fun getMonth(monthKey: String): Flow<MonthEntity?> = monthDao.getMonth(monthKey)

    fun getAllMonths(): Flow<List<MonthEntity>> = monthDao.getAllMonths()

    fun getItemsForMonth(monthKey: String): Flow<List<ItemEntity>> = itemDao.getItemsForMonth(monthKey)

    fun getExtrasForMonth(monthKey: String): Flow<List<ExtraExpenseEntity>> = extraDao.getExtrasForMonth(monthKey)

    fun getPurchasesForMonth(monthKey: String): Flow<List<ItemPurchaseEntity>> = purchaseDao.getPurchasesForMonth(monthKey)

    fun getPurchasesForItem(itemId: Long): Flow<List<ItemPurchaseEntity>> = purchaseDao.getPurchasesForItem(itemId)

    suspend fun getPurchasesForItemSync(itemId: Long): List<ItemPurchaseEntity> = purchaseDao.getPurchasesForItemSync(itemId)

    companion object {
        const val DEFAULT_BUDGET = 20000.0
    }

    /**
     * Ensures the given month exists. If missing, copies from the nearest earlier month
     * or seeds initial data with ৳20,000 budget.
     */
    suspend fun ensureMonthExists(monthKey: String) {
        db.withTransaction {
            val existing = monthDao.getMonthSync(monthKey)
            if (existing != null) {
                // If it was using the old default of 10000, upgrade to 20000
                if (existing.budget == 10000.0) {
                    monthDao.updateMonth(existing.copy(budget = DEFAULT_BUDGET))
                }
                return@withTransaction
            }

            val categories = categoryDao.getCategoriesSync()
            if (categories.isEmpty()) {
                seedInitialDatabase(monthKey)
                return@withTransaction
            }

            // Look for nearest earlier month
            val earlierMonth = monthDao.getNearestEarlierMonth(monthKey)
            if (earlierMonth != null) {
                // Copy budget and items from earlier month
                monthDao.insertMonth(MonthEntity(key = monthKey, budget = earlierMonth.budget))
                val earlierItems = itemDao.getItemsForMonthSync(earlierMonth.key)
                val newItems = earlierItems.map { item ->
                    item.copy(
                        id = 0,
                        monthKey = monthKey,
                        done = false,
                        actualPrice = null,
                        disabled = false
                    )
                }
                itemDao.insertItems(newItems)
            } else {
                // No earlier month, copy from any existing month or seed
                val allMonths = monthDao.getAllMonthsSync()
                if (allMonths.isNotEmpty()) {
                    val fallbackMonth = allMonths.first()
                    monthDao.insertMonth(MonthEntity(key = monthKey, budget = fallbackMonth.budget))
                    val fallbackItems = itemDao.getItemsForMonthSync(fallbackMonth.key)
                    val newItems = fallbackItems.map { item ->
                        item.copy(
                            id = 0,
                            monthKey = monthKey,
                            done = false,
                            actualPrice = null,
                            disabled = false
                        )
                    }
                    itemDao.insertItems(newItems)
                } else {
                    seedInitialDatabase(monthKey)
                }
            }
        }
    }

    private suspend fun seedInitialDatabase(currentMonthKey: String) {
        val categoryData = listOf(
            Triple("মসলা", "🌶️", 1),
            Triple("ডাল ও চাল", "🌾", 2),
            Triple("তেল-চিনি-লবণ", "🛢️", 3),
            Triple("মাছ", "🐟", 4),
            Triple("মাংস", "🥩", 5),
            Triple("ডিম ও সবজি", "🥚", 6),
            Triple("নাস্তা", "🍜", 7),
            Triple("পরিষ্কার সামগ্রী", "🧼", 8),
            Triple("অন্যান্য", "📦", 9)
        )

        val catMap = mutableMapOf<String, Long>()
        categoryData.forEach { (name, emoji, order) ->
            val id = categoryDao.insertCategory(CategoryEntity(name = name, emoji = emoji, sortOrder = order))
            catMap[name] = id
        }

        monthDao.insertMonth(MonthEntity(key = currentMonthKey, budget = DEFAULT_BUDGET))

        data class SeedItem(
            val catName: String,
            val name: String,
            val buyQty: Double,
            val buyUnit: String,
            val totalTaka: Double,
            val refQty: Double = buyQty,
            val refUnit: String = buyUnit
        )

        val seedItems = listOf(
            // মসলা
            SeedItem("মসলা", "পেয়াজ", 6.0, "কেজি", 300.0),
            SeedItem("মসলা", "রসুন", 2.0, "কেজি", 200.0),
            SeedItem("মসলা", "আদা", 0.5, "কেজি", 80.0),
            SeedItem("মসলা", "জিরা", 0.5, "কেজি", 190.0),
            SeedItem("মসলা", "দারচিনি, এলাচ, তেজপাতা", 1.0, "সরাসরি টাকা", 150.0),
            SeedItem("মসলা", "শুকনা মরিচ", 1.0, "সরাসরি টাকা", 40.0),
            SeedItem("মসলা", "ধনে গুড়া", 100.0, "গ্রাম", 40.0, refQty = 100.0, refUnit = "গ্রাম"),
            SeedItem("মসলা", "হলুদ", 0.5, "কেজি", 160.0),

            // ডাল ও চাল
            SeedItem("ডাল ও চাল", "চাল", 1.0, "বস্তা", 1300.0),
            SeedItem("ডাল ও চাল", "আটা", 15.0, "কেজি", 600.0),
            SeedItem("ডাল ও চাল", "মুগডাল", 0.5, "কেজি", 90.0),
            SeedItem("ডাল ও চাল", "মসুর ডাল", 0.5, "কেজি", 70.0),
            SeedItem("ডাল ও চাল", "ছোলার ডাল", 0.5, "কেজি", 60.0),

            // তেল-চিনি-লবণ
            SeedItem("তেল-চিনি-লবণ", "সয়াবিন তেল", 5.0, "লিটার", 1050.0),
            SeedItem("তেল-চিনি-লবণ", "চিনি", 1.0, "কেজি", 120.0),
            SeedItem("তেল-চিনি-লবণ", "লবণ", 2.0, "কেজি", 80.0),

            // মাছ
            SeedItem("মাছ", "রুই মাছ", 4.0, "পিস", 1200.0),
            SeedItem("মাছ", "পাকাল", 1.0, "কেজি", 1000.0),
            SeedItem("মাছ", "জিয়েল", 1.0, "কেজি", 300.0),
            SeedItem("মাছ", "টাকি", 1.0, "কেজি", 250.0),
            SeedItem("মাছ", "বাটা", 1.0, "কেজি", 300.0),
            SeedItem("মাছ", "ইলিশ", 4.0, "পিস", 1600.0),
            SeedItem("মাছ", "চিংড়ি", 0.5, "কেজি", 400.0),
            SeedItem("মাছ", "টেংরা", 1.0, "কেজি", 700.0),

            // মাংস
            SeedItem("মাংস", "ব্রয়লার মুরগি (২ কেজি)", 1.0, "পিস", 360.0),
            SeedItem("মাংস", "সোনালী মুরগি (১.৫ কেজি)", 1.0, "পিস", 500.0),
            SeedItem("মাংস", "গরু", 1.5, "কেজি", 1200.0),
            SeedItem("মাংস", "খাসি", 1.0, "কেজি", 1300.0),
            SeedItem("মাংস", "ঘেলু", 2.0, "পিস", 400.0),
            SeedItem("মাংস", "ফেকসা", 2.5, "কেজি", 600.0),
            SeedItem("মাংস", "কলিজা", 1.0, "সরাসরি টাকা", 400.0),
            SeedItem("মাংস", "পা", 1.0, "সরাসরি টাকা", 0.0),
            SeedItem("মাংস", "ভুঁড়ি", 1.0, "সরাসরি টাকা", 0.0),

            // ডিম ও সবজি
            SeedItem("ডিম ও সবজি", "ডিম", 3.0, "খাচি", 1100.0),
            SeedItem("ডিম ও সবজি", "আলু", 5.0, "কেজি", 150.0),
            SeedItem("ডিম ও সবজি", "কাঁচা সবজি", 2.0, "কেজি", 120.0),

            // নাস্তা
            SeedItem("নাস্তা", "সেমাই", 2.0, "প্যাকেট", 90.0),
            SeedItem("নাস্তা", "নুডলস", 2.0, "প্যাকেট", 160.0),
            SeedItem("নাস্তা", "সুজি", 0.5, "কেজি", 50.0),
            SeedItem("নাস্তা", "মুড়ি", 2.0, "কেজি", 200.0),
            SeedItem("নাস্তা", "ছোলাচুর", 0.5, "কেজি", 100.0),
            SeedItem("নাস্তা", "বিস্কুট", 4.0, "প্যাকেট", 200.0),

            // পরিষ্কার সামগ্রী
            SeedItem("পরিষ্কার সামগ্রী", "সাবান", 4.0, "পিস", 200.0),
            SeedItem("পরিষ্কার সামগ্রী", "ভিম", 5.0, "পিস", 50.0),
            SeedItem("পরিষ্কার সামগ্রী", "হুইল পাউডার", 2.0, "কেজি", 250.0),
            SeedItem("পরিষ্কার সামগ্রী", "হারপিক", 2.0, "পিস", 200.0),

            // অন্যান্য
            SeedItem("অন্যান্য", "খেজুর", 1.0, "কেজি", 600.0),
            SeedItem("অন্যান্য", "সাদা তিল", 100.0, "গ্রাম", 40.0, refQty = 100.0, refUnit = "গ্রাম"),
            SeedItem("অন্যান্য", "তিশি", 100.0, "গ্রাম", 30.0, refQty = 100.0, refUnit = "গ্রাম"),
            SeedItem("অন্যান্য", "মেথি", 200.0, "গ্রাম", 40.0, refQty = 200.0, refUnit = "গ্রাম"),
            SeedItem("অন্যান্য", "চিয়াসিড", 250.0, "গ্রাম", 110.0, refQty = 250.0, refUnit = "গ্রাম"),
            SeedItem("অন্যান্য", "কলা", 1.0, "সরাসরি টাকা", 200.0),
            SeedItem("অন্যান্য", "ডায়াবেটিস বিস্কুট", 1.0, "সরাসরি টাকা", 0.0)
        )

        var sortIdx = 0
        val itemsToInsert = seedItems.map { seed ->
            val catId = catMap[seed.catName] ?: 1L
            val rate = PriceCalculator.calculateRateFromRefPrice(
                refPrice = seed.totalTaka,
                refQty = seed.buyQty,
                refUnit = seed.buyUnit
            )
            val estimated = PriceCalculator.calculateEstimated(
                rate = rate,
                buyQty = seed.buyQty,
                buyUnit = seed.buyUnit
            )

            sortIdx++
            ItemEntity(
                monthKey = currentMonthKey,
                categoryId = catId,
                name = seed.name,
                buyQty = seed.buyQty,
                buyUnit = seed.buyUnit,
                rate = rate,
                refQty = seed.refQty,
                refUnit = seed.refUnit,
                estimated = estimated,
                actualPrice = null,
                done = false,
                disabled = false,
                sortOrder = sortIdx
            )
        }
        itemDao.insertItems(itemsToInsert)
    }

    suspend fun updateBudget(monthKey: String, budget: Double) {
        val existing = monthDao.getMonthSync(monthKey)
        if (existing != null) {
            monthDao.updateMonth(existing.copy(budget = budget))
        } else {
            monthDao.insertMonth(MonthEntity(key = monthKey, budget = budget))
        }
    }

    suspend fun toggleItemDone(item: ItemEntity) {
        val newDone = !item.done
        val newActualPrice = if (!newDone) null else item.actualPrice
        itemDao.updateItem(item.copy(done = newDone, actualPrice = newActualPrice))
    }

    suspend fun toggleItemDisabled(item: ItemEntity) {
        itemDao.updateItem(item.copy(disabled = !item.disabled))
    }

    suspend fun saveItem(item: ItemEntity) {
        db.withTransaction {
            val purchases = purchaseDao.getPurchasesForItemSync(item.id)
            val isDirect = UnitType.isDirect(item.buyUnit)

            if (purchases.isEmpty()) {
                val newRate = if (item.actualPrice != null && (isDirect || item.buyQty > 0)) {
                    PriceCalculator.calculateRateFromRefPrice(item.actualPrice, item.buyQty, item.buyUnit)
                } else {
                    item.rate
                }
                val newEst = PriceCalculator.calculateEstimated(newRate, item.buyQty, item.buyUnit)
                val updatedActual = if (item.done) newEst else null
                itemDao.updateItem(
                    item.copy(
                        rate = newRate,
                        estimated = newEst,
                        actualPrice = updatedActual
                    )
                )
            } else {
                val totalBoughtQty = purchases.sumOf { it.qty }
                val totalSpent = purchases.sumOf { it.price }
                val remainingQty = if (isDirect) 0.0 else maxOf(0.0, item.buyQty - totalBoughtQty)

                val newRate = if (item.actualPrice != null) {
                    if (isDirect) {
                        maxOf(item.actualPrice, totalSpent)
                    } else if (remainingQty > 0.0001 && item.actualPrice > totalSpent) {
                        PriceCalculator.calculateRateFromRefPrice(
                            item.actualPrice - totalSpent,
                            remainingQty,
                            item.buyUnit
                        )
                    } else if (item.buyQty > 0) {
                        PriceCalculator.calculateRateFromRefPrice(item.actualPrice, item.buyQty, item.buyUnit)
                    } else {
                        item.rate
                    }
                } else {
                    item.rate
                }

                val newEst = PriceCalculator.calculateEffectiveMonthlyCost(
                    currentRate = newRate,
                    buyQty = item.buyQty,
                    buyUnit = item.buyUnit,
                    purchases = purchases.map { it.qty to it.price }
                )
                val isDoneNow = if (isDirect) {
                    totalSpent >= newRate && newRate > 0
                } else {
                    totalBoughtQty >= (item.buyQty - 0.0001)
                }
                itemDao.updateItem(
                    item.copy(
                        rate = newRate,
                        estimated = newEst,
                        actualPrice = totalSpent,
                        done = isDoneNow || item.done
                    )
                )
            }
        }
    }

    suspend fun insertNewItem(
        monthKey: String,
        categoryId: Long,
        name: String,
        unit: String,
        pricePerUnit: Double,
        buyQty: Double
    ) {
        val rate = PriceCalculator.calculateRateFromRefPrice(pricePerUnit, 1.0, unit)
        val finalBuyQty = if (UnitType.isDirect(unit)) 1.0 else buyQty
        val estimated = PriceCalculator.calculateEstimated(rate, finalBuyQty, unit)

        val newItem = ItemEntity(
            monthKey = monthKey,
            categoryId = categoryId,
            name = name,
            buyQty = finalBuyQty,
            buyUnit = unit,
            rate = rate,
            refQty = 1.0,
            refUnit = unit,
            estimated = estimated,
            actualPrice = null,
            done = false,
            disabled = false,
            sortOrder = 999
        )
        itemDao.insertItem(newItem)
    }

    suspend fun updateUnitPrice(
        item: ItemEntity,
        newPrice: Double,
        newRefQty: Double,
        newRefUnit: String,
        newBuyUnit: String = item.buyUnit,
        newBuyQty: Double = item.buyQty
    ) {
        db.withTransaction {
            val purchases = purchaseDao.getPurchasesForItemSync(item.id)
            val oldEst = item.estimated
            val newRate = PriceCalculator.calculateRateFromRefPrice(newPrice, newRefQty, newRefUnit)
            val newEst = PriceCalculator.calculateEffectiveMonthlyCost(
                currentRate = newRate,
                buyQty = newBuyQty,
                buyUnit = newBuyUnit,
                purchases = purchases.map { it.qty to it.price }
            )

            val updatedActualPrice = if (purchases.isNotEmpty()) {
                purchases.sumOf { it.price }
            } else if (item.done) {
                if (item.actualPrice == null || Math.abs(item.actualPrice - oldEst) < 0.01) {
                    null
                } else {
                    item.actualPrice
                }
            } else {
                item.actualPrice
            }

            val updated = item.copy(
                rate = newRate,
                refQty = newRefQty,
                refUnit = newRefUnit,
                buyUnit = newBuyUnit,
                buyQty = newBuyQty,
                estimated = newEst,
                actualPrice = updatedActualPrice
            )
            itemDao.updateItem(updated)
        }
    }

    suspend fun deleteItem(item: ItemEntity) {
        db.withTransaction {
            purchaseDao.deletePurchasesForItem(item.id)
            itemDao.deleteItem(item)
        }
    }

    // --- Partial Purchases Functionality ---
    suspend fun addPurchase(
        itemId: Long,
        monthKey: String,
        qty: Double,
        price: Double,
        date: String,
        note: String = ""
    ) {
        db.withTransaction {
            purchaseDao.insertPurchase(
                ItemPurchaseEntity(
                    itemId = itemId,
                    monthKey = monthKey,
                    qty = qty,
                    price = price,
                    date = date,
                    note = note
                )
            )

            val item = itemDao.getItemById(itemId)
            if (item != null) {
                val purchases = purchaseDao.getPurchasesForItemSync(itemId)
                val totalBoughtQty = purchases.sumOf { it.qty }
                val totalSpent = purchases.sumOf { it.price }
                val isDirect = UnitType.isDirect(item.buyUnit)

                val newRate = if (isDirect) {
                    maxOf(item.rate, totalSpent)
                } else if (qty > 0 && price >= 0) {
                    PriceCalculator.calculateRateFromRefPrice(price, qty, item.buyUnit)
                } else {
                    item.rate
                }

                val newEstimated = PriceCalculator.calculateEffectiveMonthlyCost(
                    currentRate = newRate,
                    buyQty = item.buyQty,
                    buyUnit = item.buyUnit,
                    purchases = purchases.map { it.qty to it.price }
                )

                // If bought target reached or direct item with price reached:
                val isDoneNow = if (isDirect) {
                    totalSpent >= newRate && newRate > 0
                } else {
                    totalBoughtQty >= (item.buyQty - 0.0001)
                }

                itemDao.updateItem(
                    item.copy(
                        rate = newRate,
                        estimated = newEstimated,
                        done = if (isDoneNow) true else item.done,
                        actualPrice = totalSpent
                    )
                )
            }
        }
    }

    suspend fun deletePurchase(purchase: ItemPurchaseEntity) {
        db.withTransaction {
            purchaseDao.deletePurchase(purchase)
            val item = itemDao.getItemById(purchase.itemId)
            if (item != null) {
                val remainingPurchases = purchaseDao.getPurchasesForItemSync(purchase.itemId)
                val isDirect = UnitType.isDirect(item.buyUnit)
                if (remainingPurchases.isEmpty()) {
                    val newEst = PriceCalculator.calculateEstimated(item.rate, item.buyQty, item.buyUnit)
                    itemDao.updateItem(item.copy(actualPrice = null, done = false, estimated = newEst))
                } else {
                    val totalBoughtQty = remainingPurchases.sumOf { it.qty }
                    val totalSpent = remainingPurchases.sumOf { it.price }
                    val latest = remainingPurchases.last()
                    val revertedRate = if (isDirect) {
                        maxOf(item.rate, totalSpent)
                    } else if (latest.qty > 0) {
                        PriceCalculator.calculateRateFromRefPrice(latest.price, latest.qty, item.buyUnit)
                    } else {
                        item.rate
                    }
                    val newEst = PriceCalculator.calculateEffectiveMonthlyCost(
                        currentRate = revertedRate,
                        buyQty = item.buyQty,
                        buyUnit = item.buyUnit,
                        purchases = remainingPurchases.map { it.qty to it.price }
                    )
                    val isDoneNow = if (isDirect) {
                        totalSpent >= revertedRate && revertedRate > 0
                    } else {
                        totalBoughtQty >= (item.buyQty - 0.0001)
                    }
                    itemDao.updateItem(
                        item.copy(
                            rate = revertedRate,
                            estimated = newEst,
                            actualPrice = totalSpent,
                            done = isDoneNow
                        )
                    )
                }
            }
        }
    }

    suspend fun addExtra(monthKey: String, title: String, amount: Double, date: String) {
        extraDao.insertExtra(
            ExtraExpenseEntity(
                monthKey = monthKey,
                title = title,
                amount = amount,
                date = date
            )
        )
    }

    suspend fun deleteExtra(extra: ExtraExpenseEntity) {
        extraDao.deleteExtra(extra)
    }

    suspend fun addCategory(name: String, emoji: String) {
        val categories = categoryDao.getCategoriesSync()
        val maxOrder = categories.maxOfOrNull { it.sortOrder } ?: 0
        categoryDao.insertCategory(
            CategoryEntity(
                name = name,
                emoji = emoji.ifBlank { "📦" },
                sortOrder = maxOrder + 1
            )
        )
    }

    suspend fun updateCategory(category: CategoryEntity) {
        categoryDao.updateCategory(category)
    }

    suspend fun canDeleteCategory(categoryId: Long): Boolean {
        val usageCount = categoryDao.getCategoryUsageCount(categoryId)
        return usageCount == 0
    }

    suspend fun deleteCategory(category: CategoryEntity): Boolean {
        if (!canDeleteCategory(category.id)) return false
        categoryDao.deleteCategory(category)
        return true
    }

    // Backup & Restore
    suspend fun getAllCategoriesSync() = categoryDao.getCategoriesSync()
    suspend fun getAllMonthsSync() = monthDao.getAllMonthsSync()
    suspend fun getAllItemsSync() = itemDao.getAllItemsSync()
    suspend fun getAllExtrasSync() = extraDao.getAllExtrasSync()
    suspend fun getAllPurchasesSync() = purchaseDao.getAllPurchasesSync()

    suspend fun restoreDatabase(
        categories: List<CategoryEntity>,
        months: List<MonthEntity>,
        items: List<ItemEntity>,
        extras: List<ExtraExpenseEntity>,
        purchases: List<ItemPurchaseEntity> = emptyList()
    ) {
        db.withTransaction {
            purchaseDao.deleteAllPurchases()
            itemDao.deleteAllItems()
            extraDao.deleteAllExtras()
            categoryDao.deleteAllCategories()
            monthDao.deleteAllMonths()

            categoryDao.insertCategories(categories)
            monthDao.insertMonths(months)
            itemDao.insertItems(items)
            extraDao.insertExtras(extras)
            if (purchases.isNotEmpty()) {
                purchaseDao.insertPurchases(purchases)
            }
        }
    }
}
