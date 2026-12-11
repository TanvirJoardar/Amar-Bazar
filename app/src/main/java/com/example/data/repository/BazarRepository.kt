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
                upgradeBazarVegetableCategoryIfNeeded(monthKey)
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
                upgradeBazarVegetableCategoryIfNeeded(monthKey)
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
                    upgradeBazarVegetableCategoryIfNeeded(monthKey)
                } else {
                    seedInitialDatabase(monthKey)
                }
            }
        }
    }

    private data class SeedItem(
        val catName: String,
        val name: String,
        val buyQty: Double,
        val buyUnit: String,
        val totalTaka: Double,
        val refQty: Double = buyQty,
        val refUnit: String = buyUnit
    )

    private val vegetableItems = listOf(
        SeedItem("শাকসবজি", "আলু", 5.0, "কেজি", 150.0),
        SeedItem("শাকসবজি", "লালশাক", 1.0, "কেজি", 40.0),
        SeedItem("শাকসবজি", "সবুজ শাক", 1.0, "কেজি", 40.0),
        SeedItem("শাকসবজি", "পালং শাক", 1.0, "কেজি", 50.0),
        SeedItem("শাকসবজি", "পুঁইশাক", 1.0, "কেজি", 50.0),
        SeedItem("শাকসবজি", "মিষ্টি কুমড়ার শাক", 1.0, "কেজি", 30.0),
        SeedItem("শাকসবজি", "কচুর পাতা", 1.0, "কেজি", 30.0),
        SeedItem("শাকসবজি", "পাতাকপি", 2.0, "পিস", 60.0),
        SeedItem("শাকসবজি", "ফুলকপি", 2.0, "পিস", 80.0),
        SeedItem("শাকসবজি", "লাউ", 1.0, "পিস", 60.0),
        SeedItem("শাকসবজি", "বেগুন", 2.0, "কেজি", 100.0),
        SeedItem("শাকসবজি", "পটল", 1.0, "কেজি", 60.0),
        SeedItem("শাকসবজি", "ভেন্ডি", 1.0, "কেজি", 50.0),
        SeedItem("শাকসবজি", "বরবটি", 1.0, "কেজি", 60.0),
        SeedItem("শাকসবজি", "শিম", 1.0, "কেজি", 60.0),
        SeedItem("শাকসবজি", "মিষ্টি কুমড়া", 1.0, "পিস", 60.0),
        SeedItem("শাকসবজি", "টমেটো", 1.0, "কেজি", 80.0),
        SeedItem("শাকসবজি", "কাঁচা পেঁপে", 2.0, "কেজি", 60.0),
        SeedItem("শাকসবজি", "কাঁচা কলা", 4.0, "পিস", 40.0),
        SeedItem("শাকসবজি", "কচুর লতি", 1.0, "কেজি", 70.0),
        SeedItem("শাকসবজি", "কচুর মুখি", 1.0, "কেজি", 60.0),
        SeedItem("শাকসবজি", "ওল", 1.0, "কেজি", 60.0),
        SeedItem("শাকসবজি", "মিচুড়ি", 1.0, "কেজি", 50.0),
        SeedItem("শাকসবজি", "ধুন্দল", 1.0, "কেজি", 50.0),
        SeedItem("শাকসবজি", "মেটে আলু", 1.0, "কেজি", 60.0),
        SeedItem("শাকসবজি", "মুলা", 1.0, "কেজি", 40.0),
        SeedItem("শাকসবজি", "গাজর", 1.0, "কেজি", 80.0),
        SeedItem("শাকসবজি", "শসা", 1.0, "কেজি", 60.0),
        SeedItem("শাকসবজি", "লেবু", 4.0, "পিস", 30.0)
    )

    private val meatItems = listOf(
        SeedItem("মাংস", "ব্রয়লার মুরগি", 1.0, "পিস", 360.0),
        SeedItem("মাংস", "সোনালী মুরগি", 1.0, "পিস", 500.0),
        SeedItem("মাংস", "গরুর মাংস", 1.5, "কেজি", 1200.0),
        SeedItem("মাংস", "খাসি", 1.0, "কেজি", 1300.0),
        SeedItem("মাংস", "গরুর মগজ", 2.0, "পিস", 400.0),
        SeedItem("মাংস", "গরুর ফেফসা", 2.5, "কেজি", 600.0),
        SeedItem("মাংস", "গরুর কলিজা", 1.0, "সরাসরি টাকা", 400.0),
        SeedItem("মাংস", "খাসির পা", 1.0, "সরাসরি টাকা", 0.0),
        SeedItem("মাংস", "ভুঁড়ি", 1.0, "সরাসরি টাকা", 0.0),
        SeedItem("মাংস", "হাঁস", 1.0, "পিস", 550.0)
    )

    private val fishItems = listOf(
        SeedItem("মাছ", "রুই মাছ", 4.0, "পিস", 1200.0),
        SeedItem("মাছ", "পাকাল", 1.0, "কেজি", 1000.0),
        SeedItem("মাছ", "জিয়েল", 1.0, "কেজি", 300.0),
        SeedItem("মাছ", "টাকি", 1.0, "কেজি", 250.0),
        SeedItem("মাছ", "বাটা", 1.0, "কেজি", 300.0),
        SeedItem("মাছ", "ইলিশ", 4.0, "পিস", 1600.0),
        SeedItem("মাছ", "চিংড়ি", 0.5, "কেজি", 400.0),
        SeedItem("মাছ", "টেংরা", 1.0, "কেজি", 700.0),
        SeedItem("মাছ", "তেলাপিয়া", 1.0, "কেজি", 220.0),
        SeedItem("মাছ", "পাবদা", 0.5, "কেজি", 350.0),
        SeedItem("মাছ", "পুটি", 0.5, "কেজি", 150.0),
        SeedItem("মাছ", "বেলে", 0.5, "কেজি", 400.0)
    )

    suspend fun upgradeBazarVegetableCategoryIfNeeded(monthKey: String) {
        val categories = categoryDao.getCategoriesSync()
        val eggVegCat = categories.find { it.name == "ডিম ও সবজি" }
        var shakShobjiCat = categories.find { it.name == "শাকসবজি" }
        var eggCat = categories.find { it.name == "ডিম" }

        if (eggVegCat != null) {
            if (eggCat == null) {
                categoryDao.updateCategory(eggVegCat.copy(name = "ডিম", emoji = "🥚", sortOrder = 6))
                eggCat = eggVegCat.copy(name = "ডিম", emoji = "🥚", sortOrder = 6)
            } else {
                val items = itemDao.getAllItemsSync().filter { it.categoryId == eggVegCat.id }
                for (item in items) {
                    itemDao.updateItem(item.copy(categoryId = eggCat.id))
                }
                categoryDao.deleteCategory(eggVegCat)
            }
        } else if (eggCat == null) {
            val id = categoryDao.insertCategory(CategoryEntity(name = "ডিম", emoji = "🥚", sortOrder = 6))
            eggCat = CategoryEntity(id = id, name = "ডিম", emoji = "🥚", sortOrder = 6)
        }

        if (shakShobjiCat == null) {
            val id = categoryDao.insertCategory(CategoryEntity(name = "শাকসবজি", emoji = "🥬", sortOrder = 7))
            shakShobjiCat = CategoryEntity(id = id, name = "শাকসবজি", emoji = "🥬", sortOrder = 7)
        }

        // Keep standard sort orders
        val desiredOrders = mapOf(
            "মসলা" to 1,
            "ডাল ও চাল" to 2,
            "তেল-চিনি-লবণ" to 3,
            "মাছ" to 4,
            "মাংস" to 5,
            "ডিম" to 6,
            "শাকসবজি" to 7,
            "নাস্তা" to 8,
            "পরিষ্কার সামগ্রী" to 9,
            "অন্যান্য" to 10
        )
        val refreshedCategories = categoryDao.getCategoriesSync()
        for (cat in refreshedCategories) {
            val desired = desiredOrders[cat.name]
            if (desired != null && cat.sortOrder != desired) {
                categoryDao.updateCategory(cat.copy(sortOrder = desired))
            }
        }

        // Delete legacy generic 'কাঁচা সবজি' item
        val allItems = itemDao.getAllItemsSync()
        allItems.filter { it.name == "কাঁচা সবজি" }.forEach {
            itemDao.deleteItem(it)
        }

        // Delete bhaji dish items (already covered by curry / raw vegetables)
        val bhajiNamesToRemove = setOf(
            "পটল ভাজি",
            "মিষ্টি কুমড়া ভাজি",
            "কচুর পাতা ঘণ্ট",
            "পাতাকপি-ডাল ভাজি",
            "ফুলকপি-আলু ভাজি",
            "মুলা-বেগুন",
            "চামড়া ভাজি",
            "আলু ভাজি",
            "ধুন্দল ভাজি",
            "ঢেঁড়স ভাজি",
            "বরবটি আলু ভাজি",
            "শিম আলু ভাজি",
            "পেঁপে ভাজি",
            "কলা ঘণ্টো",
            "আলু ঘণ্টো",
            "ডাল দিয়ে পালং শাক"
        )
        allItems.filter { it.name in bhajiNamesToRemove }.forEach {
            itemDao.deleteItem(it)
        }

        // Reassign any non-egg items (like 'আলু') from 'ডিম' to 'শাকসবজি'
        allItems.filter { it.name !in bhajiNamesToRemove && it.name != "কাঁচা সবজি" && it.name != "ডিম" && it.categoryId == eggCat.id }.forEach {
            itemDao.updateItem(it.copy(categoryId = shakShobjiCat.id))
        }

        // Seed missing vegetable items for monthKey
        val targetCatId = shakShobjiCat.id
        val monthItems = itemDao.getItemsForMonthSync(monthKey)
        val existingNamesLower = monthItems.filter { it.categoryId == targetCatId }.map { it.name.trim().lowercase() }.toSet()

        var sortIdx = (monthItems.maxOfOrNull { it.sortOrder } ?: 0) + 1
        val itemsToAdd = vegetableItems.filter { it.name.trim().lowercase() !in existingNamesLower }.map { seed ->
            val rate = PriceCalculator.calculateRateFromRefPrice(seed.totalTaka, seed.buyQty, seed.buyUnit)
            val estimated = PriceCalculator.calculateEstimated(rate, seed.buyQty, seed.buyUnit)
            ItemEntity(
                monthKey = monthKey,
                categoryId = targetCatId,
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
                sortOrder = sortIdx++
            )
        }
        if (itemsToAdd.isNotEmpty()) {
            itemDao.insertItems(itemsToAdd)
        }

        // Sync meat items from meal list
        val meatCat = categories.find { it.name == "মাংস" }
        if (meatCat != null) {
            val meatRenames = mapOf(
                "গরু" to "গরুর মাংস",
                "কলিজা" to "গরুর কলিজা",
                "ফেকসা" to "গরুর ফেফসা",
                "ঘেলু" to "গরুর মগজ",
                "পা" to "খাসির পা",
                "ব্রয়লার মুরগি (২ কেজি)" to "ব্রয়লার মুরগি",
                "সোনালী মুরগি (১.৫ কেজি)" to "সোনালী মুরগি"
            )
            allItems.filter { it.categoryId == meatCat.id && it.name in meatRenames }.forEach { oldItem ->
                val newName = meatRenames[oldItem.name] ?: return@forEach
                if (allItems.none { it.categoryId == meatCat.id && it.name == newName }) {
                    itemDao.updateItem(oldItem.copy(name = newName))
                }
            }

            val refreshedMonthItems = itemDao.getItemsForMonthSync(monthKey)
            val existingMeatNamesLower = refreshedMonthItems
                .filter { it.categoryId == meatCat.id }
                .map { it.name.trim().lowercase() }
                .toSet()

            var meatSortIdx = (refreshedMonthItems.maxOfOrNull { it.sortOrder } ?: 0) + 1
            val missingMeatToAdd = meatItems.filter { seed ->
                val seedLower = seed.name.trim().lowercase()
                seedLower !in existingMeatNamesLower &&
                    when (seed.name) {
                        "গরুর মাংস" -> "গরু" !in existingMeatNamesLower
                        "গরুর কলিজা" -> "কলিজা" !in existingMeatNamesLower
                        "গরুর ফেফসা" -> "ফেকসা" !in existingMeatNamesLower
                        "গরুর মগজ" -> "ঘেলু" !in existingMeatNamesLower
                        "খাসির পা" -> "পা" !in existingMeatNamesLower
                        "ব্রয়লার মুরগি" -> "ব্রয়লার মুরগি (২ কেজি)" !in existingMeatNamesLower
                        "সোনালী মুরগি" -> "সোনালী মুরগি (১.৫ কেজি)" !in existingMeatNamesLower
                        else -> true
                    }
            }.map { seed ->
                val rate = PriceCalculator.calculateRateFromRefPrice(seed.totalTaka, seed.buyQty, seed.buyUnit)
                val estimated = PriceCalculator.calculateEstimated(rate, seed.buyQty, seed.buyUnit)
                ItemEntity(
                    monthKey = monthKey,
                    categoryId = meatCat.id,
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
                    sortOrder = meatSortIdx++
                )
            }
            if (missingMeatToAdd.isNotEmpty()) {
                itemDao.insertItems(missingMeatToAdd)
            }
        }

        // Sync fish items from meal list
        val fishCat = categories.find { it.name == "মাছ" }
        if (fishCat != null) {
            val refreshedMonthItems = itemDao.getItemsForMonthSync(monthKey)
            val existingFishNamesLower = refreshedMonthItems
                .filter { it.categoryId == fishCat.id }
                .map { it.name.trim().lowercase() }
                .toSet()

            var fishSortIdx = (refreshedMonthItems.maxOfOrNull { it.sortOrder } ?: 0) + 1
            val missingFishToAdd = fishItems.filter { seed ->
                val seedLower = seed.name.trim().lowercase()
                seedLower !in existingFishNamesLower &&
                    when (seed.name) {
                        "রুই মাছ" -> "রুই" !in existingFishNamesLower
                        "রুই" -> "রুই মাছ" !in existingFishNamesLower
                        else -> true
                    }
            }.map { seed ->
                val rate = PriceCalculator.calculateRateFromRefPrice(seed.totalTaka, seed.buyQty, seed.buyUnit)
                val estimated = PriceCalculator.calculateEstimated(rate, seed.buyQty, seed.buyUnit)
                ItemEntity(
                    monthKey = monthKey,
                    categoryId = fishCat.id,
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
                    sortOrder = fishSortIdx++
                )
            }
            if (missingFishToAdd.isNotEmpty()) {
                itemDao.insertItems(missingFishToAdd)
            }
        }

        // Split legacy combined spice item ("দারচিনি, এলাচ, তেজপাতা") into 3 separate items
        splitCombinedSpiceItemsIfNeeded()
    }

    private suspend fun splitCombinedSpiceItemsIfNeeded() {
        val allExistingItems = itemDao.getAllItemsSync()
        val combinedSpices = allExistingItems.filter { item ->
            val n = item.name.trim()
            n == "দারচিনি, এলাচ, তেজপাতা" ||
                (n.contains("দারচিনি") && n.contains("এলাচ") && n.contains("তেজপাতা"))
        }
        if (combinedSpices.isEmpty()) return

        val splitSeeds = listOf(
            SeedItem("মসলা", "দারচিনি", 1.0, "সরাসরি টাকা", 30.0),
            SeedItem("মসলা", "এলাচ", 1.0, "সরাসরি টাকা", 100.0),
            SeedItem("মসলা", "তেজপাতা", 1.0, "সরাসরি টাকা", 30.0)
        )

        for (combined in combinedSpices) {
            purchaseDao.deletePurchasesForItem(combined.id)
            itemDao.deleteItem(combined)

            val monthItems = itemDao.getItemsForMonthSync(combined.monthKey)
            val existingNamesLower = monthItems
                .filter { it.categoryId == combined.categoryId }
                .map { it.name.trim().lowercase() }
                .toSet()

            val toInsertSeeds = splitSeeds.filter { it.name.trim().lowercase() !in existingNamesLower }
            if (toInsertSeeds.isEmpty()) continue

            val shift = toInsertSeeds.size - 1
            if (shift > 0) {
                val shiftedItems = monthItems
                    .filter { it.sortOrder > combined.sortOrder }
                    .map { it.copy(sortOrder = it.sortOrder + shift) }
                if (shiftedItems.isNotEmpty()) {
                    itemDao.updateItems(shiftedItems)
                }
            }

            var nextSort = combined.sortOrder
            val newItems = toInsertSeeds.map { seed ->
                val rate = PriceCalculator.calculateRateFromRefPrice(seed.totalTaka, seed.buyQty, seed.buyUnit)
                val estimated = PriceCalculator.calculateEstimated(rate, seed.buyQty, seed.buyUnit)
                ItemEntity(
                    monthKey = combined.monthKey,
                    categoryId = combined.categoryId,
                    name = seed.name,
                    buyQty = seed.buyQty,
                    buyUnit = seed.buyUnit,
                    rate = rate,
                    refQty = seed.refQty,
                    refUnit = seed.refUnit,
                    estimated = estimated,
                    actualPrice = null,
                    done = false,
                    disabled = combined.disabled,
                    sortOrder = nextSort++
                )
            }
            itemDao.insertItems(newItems)
        }
    }

    private suspend fun seedInitialDatabase(currentMonthKey: String) {
        val categoryData = listOf(
            Triple("মসলা", "🌶️", 1),
            Triple("ডাল ও চাল", "🌾", 2),
            Triple("তেল-চিনি-লবণ", "🛢️", 3),
            Triple("মাছ", "🐟", 4),
            Triple("মাংস", "🥩", 5),
            Triple("ডিম", "🥚", 6),
            Triple("শাকসবজি", "🥬", 7),
            Triple("নাস্তা", "🍜", 8),
            Triple("পরিষ্কার সামগ্রী", "🧼", 9),
            Triple("অন্যান্য", "📦", 10)
        )

        val catMap = mutableMapOf<String, Long>()
        categoryData.forEach { (name, emoji, order) ->
            val id = categoryDao.insertCategory(CategoryEntity(name = name, emoji = emoji, sortOrder = order))
            catMap[name] = id
        }

        monthDao.insertMonth(MonthEntity(key = currentMonthKey, budget = DEFAULT_BUDGET))

        val seedItems = buildList {
            // মসলা
            add(SeedItem("মসলা", "পেয়াজ", 6.0, "কেজি", 300.0))
            add(SeedItem("মসলা", "রসুন", 2.0, "কেজি", 200.0))
            add(SeedItem("মসলা", "আদা", 0.5, "কেজি", 80.0))
            add(SeedItem("মসলা", "জিরা", 0.5, "কেজি", 190.0))
            add(SeedItem("মসলা", "দারচিনি", 1.0, "সরাসরি টাকা", 30.0))
            add(SeedItem("মসলা", "এলাচ", 1.0, "সরাসরি টাকা", 100.0))
            add(SeedItem("মসলা", "তেজপাতা", 1.0, "সরাসরি টাকা", 30.0))
            add(SeedItem("মসলা", "শুকনা মরিচ", 1.0, "সরাসরি টাকা", 40.0))
            add(SeedItem("মসলা", "ধনে গুড়া", 100.0, "গ্রাম", 40.0, refQty = 100.0, refUnit = "গ্রাম"))
            add(SeedItem("মসলা", "হলুদ", 0.5, "কেজি", 160.0))

            // ডাল ও চাল
            add(SeedItem("ডাল ও চাল", "চাল", 1.0, "বস্তা", 1300.0))
            add(SeedItem("ডাল ও চাল", "আটা", 15.0, "কেজি", 600.0))
            add(SeedItem("ডাল ও চাল", "মুগডাল", 0.5, "কেজি", 90.0))
            add(SeedItem("ডাল ও চাল", "মসুর ডাল", 0.5, "কেজি", 70.0))
            add(SeedItem("ডাল ও চাল", "ছোলার ডাল", 0.5, "কেজি", 60.0))

            // তেল-চিনি-লবণ
            add(SeedItem("তেল-চিনি-লবণ", "সয়াবিন তেল", 5.0, "লিটার", 1050.0))
            add(SeedItem("তেল-চিনি-লবণ", "চিনি", 1.0, "কেজি", 120.0))
            add(SeedItem("তেল-চিনি-লবণ", "লবণ", 2.0, "কেজি", 80.0))

            // মাছ (১২টি মিল আইটেম)
            addAll(fishItems)

            // মাংস (মিল লিস্টের ৯টি আইটেম + খাসি)
            addAll(meatItems)

            // ডিম
            add(SeedItem("ডিম", "ডিম", 3.0, "খাচি", 1100.0))

            // শাকসবজি
            addAll(vegetableItems)

            // নাস্তা
            add(SeedItem("নাস্তা", "সেমাই", 2.0, "প্যাকেট", 90.0))
            add(SeedItem("নাস্তা", "নুডলস", 2.0, "প্যাকেট", 160.0))
            add(SeedItem("নাস্তা", "সুজি", 0.5, "কেজি", 50.0))
            add(SeedItem("নাস্তা", "মুড়ি", 2.0, "কেজি", 200.0))
            add(SeedItem("নাস্তা", "ছোলাচুর", 0.5, "কেজি", 100.0))
            add(SeedItem("নাস্তা", "বিস্কুট", 4.0, "প্যাকেট", 200.0))

            // পরিষ্কার সামগ্রী
            add(SeedItem("পরিষ্কার সামগ্রী", "সাবান", 4.0, "পিস", 200.0))
            add(SeedItem("পরিষ্কার সামগ্রী", "ভিম", 5.0, "পিস", 50.0))
            add(SeedItem("পরিষ্কার সামগ্রী", "হুইল পাউডার", 2.0, "কেজি", 250.0))
            add(SeedItem("পরিষ্কার সামগ্রী", "হারপিক", 2.0, "পিস", 200.0))

            // অন্যান্য
            add(SeedItem("অন্যান্য", "খেজুর", 1.0, "কেজি", 600.0))
            add(SeedItem("অন্যান্য", "সাদা তিল", 100.0, "গ্রাম", 40.0, refQty = 100.0, refUnit = "গ্রাম"))
            add(SeedItem("অন্যান্য", "তিশি", 100.0, "গ্রাম", 30.0, refQty = 100.0, refUnit = "গ্রাম"))
            add(SeedItem("অন্যান্য", "মেথি", 200.0, "গ্রাম", 40.0, refQty = 200.0, refUnit = "গ্রাম"))
            add(SeedItem("অন্যান্য", "চিয়াসিড", 250.0, "গ্রাম", 110.0, refQty = 250.0, refUnit = "গ্রাম"))
            add(SeedItem("অন্যান্য", "কলা", 1.0, "সরাসরি টাকা", 200.0))
            add(SeedItem("অন্যান্য", "ডায়াবেটিস বিস্কুট", 1.0, "সরাসরি টাকা", 0.0))
        }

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
            val latestItem = itemDao.getItemById(item.id) ?: item
            val purchases = purchaseDao.getPurchasesForItemSync(latestItem.id)
            val newRate = PriceCalculator.calculateRateFromRefPrice(newPrice, newRefQty, newRefUnit)
            val newEst = PriceCalculator.calculateEffectiveMonthlyCost(
                currentRate = newRate,
                buyQty = newBuyQty,
                buyUnit = newBuyUnit,
                purchases = purchases.map { it.qty to it.price }
            )

            val updatedActualPrice = if (purchases.isNotEmpty()) {
                purchases.sumOf { it.price }
            } else {
                null
            }

            val updated = latestItem.copy(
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
            splitCombinedSpiceItemsIfNeeded()
        }
    }
}
