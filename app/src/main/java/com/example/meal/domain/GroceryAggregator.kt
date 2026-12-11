package com.example.meal.domain

import com.example.data.model.ItemEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodRecipeIngredient
import com.example.meal.data.model.GroceryListItemEntity

data class AggregatedGroceryLine(
    val ingredientId: Long?,
    val itemName: String,
    val categoryName: String,
    val quantity: Double,
    val unit: String
)

data class MissingIngredientDish(
    val foodItem: FoodItemEntity,
    val occurrences: Int
)

data class GroceryAggregationResult(
    val items: List<AggregatedGroceryLine>,
    val missingRecipeDishes: List<MissingIngredientDish>
)

object GroceryAggregator {

    private const val DEFAULT_RECIPE_SERVINGS = 4.0

    fun aggregate(
        days: List<ParsedDayPlan>,
        allFoods: List<FoodItemEntity>,
        recipeIngredients: List<FoodRecipeIngredient>,
        servings: Int
    ): GroceryAggregationResult {
        val safeServings = maxOf(1, servings)
        val scaleFactor = safeServings / DEFAULT_RECIPE_SERVINGS
        val foodMap = allFoods.associateBy { it.id }
        val recipesByFoodId = recipeIngredients.groupBy { it.foodItemId }

        val dishCounts = mutableMapOf<Long, Int>()
        var dalOccurrences = 0

        for (day in days) {
            val idsToday = day.breakfastItemIds +
                day.lunchVegetableIds +
                day.lunchCurryIds +
                day.lunchBhortaIds +
                day.lunchSaladIds +
                day.lunchExtraIds +
                day.dinnerItemIds

            idsToday.forEach { id ->
                dishCounts[id] = (dishCounts[id] ?: 0) + 1
            }

            if (day.lunchDalIncluded) {
                val hasExplicitDalDish = (day.lunchCurryIds + day.lunchBhortaIds).any { id ->
                    foodMap[id]?.isDal == true && foodMap[id]?.name == "ডাল রান্না"
                }
                if (!hasExplicitDalDish) {
                    dalOccurrences++
                }
            }
        }

        // Accumulate base quantities per canonical aggregation key
        data class MutableBucket(
            val ingredientId: Long?,
            val itemName: String,
            val categoryName: String,
            var baseQty: Double,
            val baseUnit: String,
            val preferredLargeUnit: Boolean
        )

        val buckets = linkedMapOf<String, MutableBucket>()
        val missingDishes = mutableListOf<MissingIngredientDish>()

        fun addIngredientQuantity(
            ingredientId: Long?,
            name: String,
            category: String,
            rawQty: Double,
            rawUnit: String
        ) {
            val normalizedName = name.trim().lowercase()
            val (family, convertedQty, canonicalBaseUnit) = normalizeToCanonicalUnit(rawQty, rawUnit)
            val key = "$normalizedName|$family"
            val existing = buckets[key]
            val wantsLargeUnit = rawUnit.trim() == "কেজি" || rawUnit.trim() == "লিটার"
            if (existing == null) {
                buckets[key] = MutableBucket(
                    ingredientId = ingredientId,
                    itemName = name.trim(),
                    categoryName = category.ifBlank { "সাধারণ" },
                    baseQty = convertedQty,
                    baseUnit = canonicalBaseUnit,
                    preferredLargeUnit = wantsLargeUnit
                )
            } else {
                existing.baseQty += convertedQty
            }
        }

        for ((foodId, count) in dishCounts) {
            val food = foodMap[foodId] ?: continue
            val recipe = recipesByFoodId[foodId].orEmpty()
            if (recipe.isEmpty()) {
                missingDishes.add(MissingIngredientDish(foodItem = food, occurrences = count))
            } else {
                for (ing in recipe) {
                    addIngredientQuantity(
                        ingredientId = ing.ingredientId,
                        name = ing.ingredientName,
                        category = ing.ingredientCategory,
                        rawQty = ing.quantity * count * scaleFactor,
                        rawUnit = ing.unit
                    )
                }
            }
        }

        // Also aggregate base Dal recipe when lunchDalIncluded = true
        if (dalOccurrences > 0) {
            val dalFood = allFoods.find { it.name.trim() == "ডাল রান্না" }
            val dalRecipe = dalFood?.let { recipesByFoodId[it.id] }.orEmpty()
            if (dalRecipe.isNotEmpty()) {
                for (ing in dalRecipe) {
                    addIngredientQuantity(
                        ingredientId = ing.ingredientId,
                        name = ing.ingredientName,
                        category = ing.ingredientCategory,
                        rawQty = ing.quantity * dalOccurrences * scaleFactor,
                        rawUnit = ing.unit
                    )
                }
            } else {
                val fallbackDal = listOf(
                    Triple("মসুর ডাল", "ডাল ও চাল", 30.0 to "গ্রাম"),
                    Triple("পেয়াজ", "মসলা", 30.0 to "গ্রাম"),
                    Triple("রসুন", "মসলা", 10.0 to "গ্রাম"),
                    Triple("হলুদ", "মসলা", 3.0 to "গ্রাম"),
                    Triple("সয়াবিন তেল", "তেল-চিনি-লবণ", 15.0 to "মিলি"),
                    Triple("লবণ", "তেল-চিনি-লবণ", 4.0 to "গ্রাম")
                )
                fallbackDal.forEach { (ingName, ingCat, qtyUnit) ->
                    addIngredientQuantity(
                        ingredientId = null,
                        name = ingName,
                        category = ingCat,
                        rawQty = qtyUnit.first * dalOccurrences * scaleFactor,
                        rawUnit = qtyUnit.second
                    )
                }
            }
        }

        val aggregatedLines = buckets.values.map { bucket ->
            val (displayQty, displayUnit) = formatDisplayQuantity(bucket.baseQty, bucket.baseUnit)
            AggregatedGroceryLine(
                ingredientId = bucket.ingredientId,
                itemName = bucket.itemName,
                categoryName = bucket.categoryName,
                quantity = roundTo3Decimals(displayQty),
                unit = displayUnit
            )
        }.sortedWith(compareBy({ it.categoryName }, { it.itemName }))

        return GroceryAggregationResult(
            items = aggregatedLines,
            missingRecipeDishes = missingDishes.sortedBy { it.foodItem.name }
        )
    }

    private fun normalizeToCanonicalUnit(qty: Double, unit: String): Triple<String, Double, String> {
        return when (unit.trim()) {
            "কেজি", "kg", "KG" -> Triple("WEIGHT", qty * 1000.0, "গ্রাম")
            "গ্রাম", "g", "gm" -> Triple("WEIGHT", qty, "গ্রাম")
            "লিটার", "L", "l", "liter" -> Triple("VOLUME", qty * 1000.0, "মিলি")
            "মিলি", "ml", "ML" -> Triple("VOLUME", qty, "মিলি")
            else -> Triple("UNIT_${unit.trim()}", qty, unit.trim().ifBlank { "পিস" })
        }
    }

    private fun formatDisplayQuantity(baseQty: Double, baseUnit: String): Pair<Double, String> {
        return when (baseUnit) {
            "গ্রাম" -> if (baseQty >= 1000.0) (baseQty / 1000.0) to "কেজি" else baseQty to "গ্রাম"
            "মিলি" -> if (baseQty >= 1000.0) (baseQty / 1000.0) to "লিটার" else baseQty to "মিলি"
            else -> baseQty to baseUnit
        }
    }

    fun convertBetweenCompatibleUnits(qty: Double, fromUnit: String, toUnit: String): Double? {
        val (fromFamily, fromBase, _) = normalizeToCanonicalUnit(qty, fromUnit)
        val (toFamily, _, _) = normalizeToCanonicalUnit(1.0, toUnit)
        if (fromFamily != toFamily) return null
        return when (toUnit.trim()) {
            "কেজি", "লিটার", "kg", "liter" -> roundTo3Decimals(fromBase / 1000.0)
            "গ্রাম", "মিলি", "g", "ml" -> roundTo3Decimals(fromBase)
            else -> roundTo3Decimals(qty)
        }
    }

    private fun roundTo3Decimals(value: Double): Double {
        return Math.round(value * 1000.0) / 1000.0
    }
}

data class BazarTransferPlan(
    val itemsToInsert: List<Pair<GroceryListItemEntity, String>>, // item + normalized target unit
    val itemsToUpdate: List<Triple<ItemEntity, Double, GroceryListItemEntity>>, // existing item, added qty in existing unit, source grocery item
    val incompatibleMatches: List<Pair<GroceryListItemEntity, ItemEntity>>
)

object BazarTransferPlanner {

    fun buildTransferPlan(
        groceryItems: List<GroceryListItemEntity>,
        existingBazarItems: List<ItemEntity>
    ): BazarTransferPlan {
        val activeGrocery = groceryItems.filter { it.quantity > 0.0 }
        val toInsert = mutableListOf<Pair<GroceryListItemEntity, String>>()
        val toUpdate = mutableListOf<Triple<ItemEntity, Double, GroceryListItemEntity>>()
        val incompatible = mutableListOf<Pair<GroceryListItemEntity, ItemEntity>>()

        val existingByNormName = existingBazarItems.associateBy { normalizeName(it.name) }

        for (gItem in activeGrocery) {
            val norm = normalizeName(gItem.itemName)
            val match = existingByNormName[norm]
                ?: existingByNormName[normalizeName("$norm মাছ")]
                ?: existingByNormName[normalizeName(norm.removeSuffix(" মাছ"))]
            if (match == null) {
                toInsert.add(gItem to mapToBazarUnit(gItem.unit))
            } else {
                val bazarUnit = match.buyUnit
                val convertedQty = convertGroceryToBazarQty(gItem.quantity, gItem.unit, bazarUnit)
                if (convertedQty != null) {
                    toUpdate.add(Triple(match, convertedQty, gItem))
                } else {
                    incompatible.add(gItem to match)
                }
            }
        }

        return BazarTransferPlan(
            itemsToInsert = toInsert,
            itemsToUpdate = toUpdate,
            incompatibleMatches = incompatible
        )
    }

    fun convertGroceryToBazarQty(qty: Double, groceryUnit: String, bazarUnit: String): Double? {
        if (groceryUnit.trim() == bazarUnit.trim()) return qty
        return GroceryAggregator.convertBetweenCompatibleUnits(qty, groceryUnit, bazarUnit)
    }

    fun mapToBazarUnit(unit: String): String {
        return when (unit.trim()) {
            "মিলি" -> "লিটার"
            "কেজি", "গ্রাম", "লিটার", "পিস", "প্যাকেট", "খাচি", "বস্তা", "সেট", "সরাসরি টাকা" -> unit.trim()
            else -> "পিস"
        }
    }

    private fun normalizeName(name: String): String {
        return name.trim().lowercase().replace("\\s+".toRegex(), " ")
    }
}
