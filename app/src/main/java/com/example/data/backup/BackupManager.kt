package com.example.data.backup

import com.example.data.model.CategoryEntity
import com.example.data.model.ExtraExpenseEntity
import com.example.data.model.ItemEntity
import com.example.data.model.ItemPurchaseEntity
import com.example.data.model.MonthEntity
import com.example.data.repository.BazarRepository
import org.json.JSONArray
import org.json.JSONObject

object BackupManager {

    suspend fun exportToJson(repository: BazarRepository): String {
        val root = JSONObject()

        // Categories
        val categories = repository.getAllCategoriesSync()
        val catArray = JSONArray()
        for (c in categories) {
            val obj = JSONObject()
            obj.put("id", c.id)
            obj.put("name", c.name)
            obj.put("emoji", c.emoji)
            obj.put("sortOrder", c.sortOrder)
            catArray.put(obj)
        }
        root.put("categories", catArray)

        // Months
        val months = repository.getAllMonthsSync()
        val monthArray = JSONArray()
        for (m in months) {
            val obj = JSONObject()
            obj.put("key", m.key)
            obj.put("budget", m.budget)
            monthArray.put(obj)
        }
        root.put("months", monthArray)

        // Items
        val items = repository.getAllItemsSync()
        val itemArray = JSONArray()
        for (i in items) {
            val obj = JSONObject()
            obj.put("id", i.id)
            obj.put("monthKey", i.monthKey)
            obj.put("categoryId", i.categoryId)
            obj.put("name", i.name)
            obj.put("buyQty", i.buyQty)
            obj.put("buyUnit", i.buyUnit)
            obj.put("rate", i.rate)
            obj.put("refQty", i.refQty)
            obj.put("refUnit", i.refUnit)
            obj.put("estimated", i.estimated)
            if (i.actualPrice != null) {
                obj.put("actualPrice", i.actualPrice)
            }
            obj.put("done", i.done)
            obj.put("disabled", i.disabled)
            obj.put("sortOrder", i.sortOrder)
            itemArray.put(obj)
        }
        root.put("items", itemArray)

        // Extras
        val extras = repository.getAllExtrasSync()
        val extraArray = JSONArray()
        for (e in extras) {
            val obj = JSONObject()
            obj.put("id", e.id)
            obj.put("monthKey", e.monthKey)
            obj.put("title", e.title)
            obj.put("amount", e.amount)
            obj.put("date", e.date)
            extraArray.put(obj)
        }
        root.put("extras", extraArray)

        // Purchases
        val purchases = repository.getAllPurchasesSync()
        val purchaseArray = JSONArray()
        for (p in purchases) {
            val obj = JSONObject()
            obj.put("id", p.id)
            obj.put("itemId", p.itemId)
            obj.put("monthKey", p.monthKey)
            obj.put("qty", p.qty)
            obj.put("price", p.price)
            obj.put("date", p.date)
            obj.put("note", p.note)
            purchaseArray.put(obj)
        }
        root.put("purchases", purchaseArray)

        return root.toString(2)
    }

    fun isValidBackupJson(jsonString: String): Boolean {
        return try {
            val root = JSONObject(jsonString)
            val hasCategories = root.optJSONArray("categories") != null
            val hasMonths = root.optJSONArray("months") != null
            val hasItems = root.optJSONArray("items") != null
            hasCategories && hasMonths && hasItems
        } catch (e: Exception) {
            false
        }
    }

    suspend fun importFromJson(jsonString: String, repository: BazarRepository): Boolean {
        try {
            if (!isValidBackupJson(jsonString)) return false
            val root = JSONObject(jsonString)

            val categories = mutableListOf<CategoryEntity>()
            val catArray = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until catArray.length()) {
                val obj = catArray.getJSONObject(i)
                categories.add(
                    CategoryEntity(
                        id = obj.optLong("id", 0L),
                        name = obj.getString("name"),
                        emoji = obj.optString("emoji", "📦"),
                        sortOrder = obj.optInt("sortOrder", i)
                    )
                )
            }

            val months = mutableListOf<MonthEntity>()
            val monthArray = root.optJSONArray("months") ?: JSONArray()
            for (i in 0 until monthArray.length()) {
                val obj = monthArray.getJSONObject(i)
                months.add(
                    MonthEntity(
                        key = obj.getString("key"),
                        budget = obj.optDouble("budget", 20000.0)
                    )
                )
            }

            val items = mutableListOf<ItemEntity>()
            val itemArray = root.optJSONArray("items") ?: JSONArray()
            for (i in 0 until itemArray.length()) {
                val obj = itemArray.getJSONObject(i)
                val actual = if (obj.has("actualPrice") && !obj.isNull("actualPrice")) obj.getDouble("actualPrice") else null
                items.add(
                    ItemEntity(
                        id = obj.optLong("id", 0L),
                        monthKey = obj.getString("monthKey"),
                        categoryId = obj.getLong("categoryId"),
                        name = obj.getString("name"),
                        buyQty = obj.optDouble("buyQty", 1.0),
                        buyUnit = obj.getString("buyUnit"),
                        rate = obj.optDouble("rate", 0.0),
                        refQty = obj.optDouble("refQty", 1.0),
                        refUnit = obj.getString("refUnit"),
                        estimated = obj.optDouble("estimated", 0.0),
                        actualPrice = actual,
                        done = obj.optBoolean("done", false),
                        disabled = obj.optBoolean("disabled", false),
                        sortOrder = obj.optInt("sortOrder", i)
                    )
                )
            }

            val extras = mutableListOf<ExtraExpenseEntity>()
            val extraArray = root.optJSONArray("extras") ?: JSONArray()
            for (i in 0 until extraArray.length()) {
                val obj = extraArray.getJSONObject(i)
                extras.add(
                    ExtraExpenseEntity(
                        id = obj.optLong("id", 0L),
                        monthKey = obj.getString("monthKey"),
                        title = obj.getString("title"),
                        amount = obj.optDouble("amount", 0.0),
                        date = obj.optString("date", "")
                    )
                )
            }

            val purchases = mutableListOf<ItemPurchaseEntity>()
            val purchaseArray = root.optJSONArray("purchases") ?: JSONArray()
            for (i in 0 until purchaseArray.length()) {
                val obj = purchaseArray.getJSONObject(i)
                purchases.add(
                    ItemPurchaseEntity(
                        id = obj.optLong("id", 0L),
                        itemId = obj.getLong("itemId"),
                        monthKey = obj.getString("monthKey"),
                        qty = obj.getDouble("qty"),
                        price = obj.getDouble("price"),
                        date = obj.optString("date", ""),
                        note = obj.optString("note", "")
                    )
                )
            }

            repository.restoreDatabase(categories, months, items, extras, purchases)
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }
}
