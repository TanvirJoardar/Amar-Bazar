package com.example.meal.domain

import com.example.data.model.ItemEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodRecipeIngredient
import com.example.meal.data.model.FoodType
import com.example.meal.data.model.GroceryListItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroceryAndBazarTest {

    @Test
    fun `aggregates ingredients merges duplicate grams and kg and scales by servings`() {
        val fishFood = FoodItemEntity(1, "রুই মাছ", 4, FoodType.FISH, isVegetarian = false, containsFish = true)
        val vegFood = FoodItemEntity(2, "আলু ভাজি", 2, FoodType.VEGETABLE_FRY, isVegetarian = true)
        val noRecipeFood = FoodItemEntity(3, "নতুন খাবার", 2, FoodType.CUSTOM)

        val recipes = listOf(
            FoodRecipeIngredient(1, 1, 10, "আলু", "সবজি ও শাক", 500.0, "গ্রাম"),
            FoodRecipeIngredient(2, 1, 11, "রুই মাছ", "মাছ ও মাংস", 600.0, "গ্রাম"),
            FoodRecipeIngredient(3, 2, 10, "আলু", "সবজি ও শাক", 1.0, "কেজি"),
            FoodRecipeIngredient(4, 1, 12, "সয়াবিন তেল", "তেল ও ঘি", 500.0, "মিলি"),
            FoodRecipeIngredient(5, 2, 12, "সয়াবিন তেল", "তেল ও ঘি", 1.0, "লিটার")
        )

        val day = ParsedDayPlan(
            date = "2025-03-01",
            dayName = "শনিবার",
            weekNumber = 1,
            mealType = "normal",
            breakfastBaseItem = "রুটি",
            breakfastItemIds = listOf(vegFood.id),
            lunchBaseItem = "ভাত",
            lunchVegetableIds = listOf(noRecipeFood.id),
            lunchCurryIds = listOf(fishFood.id),
            lunchBhortaIds = emptyList(),
            lunchDalIncluded = false,
            lunchSaladIds = emptyList(),
            lunchExtraIds = emptyList(),
            dinnerBaseItem = "ভাত",
            dinnerItemIds = listOf(vegFood.id) // vegFood used twice -> 2 kg potato from veg + 0.5 kg from fish = 2.5 kg!
        )

        val result4 = GroceryAggregator.aggregate(
            days = listOf(day),
            allFoods = listOf(fishFood, vegFood, noRecipeFood),
            recipeIngredients = recipes,
            servings = 4
        )

        // Missing recipe dish detected
        assertEquals(1, result4.missingRecipeDishes.size)
        assertEquals("নতুন খাবার", result4.missingRecipeDishes[0].foodItem.name)

        // Potato: 500g + 2*1000g = 2500g -> 2.5 কেজি
        val potato = result4.items.first { it.itemName == "আলু" }
        assertEquals("কেজি", potato.unit)
        assertEquals(2.5, potato.quantity, 0.001)

        // Oil: 500ml + 2*1000ml = 2500ml -> 2.5 লিটার
        val oil = result4.items.first { it.itemName == "সয়াবিন তেল" }
        assertEquals("লিটার", oil.unit)
        assertEquals(2.5, oil.quantity, 0.001)

        // Scaling to 8 servings doubles quantities
        val result8 = GroceryAggregator.aggregate(
            days = listOf(day),
            allFoods = listOf(fishFood, vegFood, noRecipeFood),
            recipeIngredients = recipes,
            servings = 8
        )
        val potato8 = result8.items.first { it.itemName == "আলু" }
        assertEquals(5.0, potato8.quantity, 0.001)
    }

    @Test
    fun `bazar transfer planner inserts new items updates compatible matches and skips incompatible units`() {
        val groceryItems = listOf(
            GroceryListItemEntity(1, 1, 10, "রসুন", "মসলা", 500.0, "গ্রাম"),
            GroceryListItemEntity(2, 1, 11, "রুই মাছ", "মাছ ও মাংস", 1.5, "কেজি"),
            GroceryListItemEntity(3, 1, 12, "পটল", "সবজি", 500.0, "গ্রাম") // incompatible with পিস
        )
        val existingBazar = listOf(
            ItemEntity(
                id = 100, monthKey = "2026-12", categoryId = 1, name = "রসুন",
                buyQty = 2.0, buyUnit = "কেজি", rate = 100.0, refQty = 1.0, refUnit = "কেজি",
                estimated = 200.0, actualPrice = null, done = false, disabled = false, sortOrder = 1
            ),
            ItemEntity(
                id = 101, monthKey = "2026-12", categoryId = 2, name = "পটল",
                buyQty = 4.0, buyUnit = "পিস", rate = 10.0, refQty = 1.0, refUnit = "পিস",
                estimated = 40.0, actualPrice = null, done = false, disabled = false, sortOrder = 2
            )
        )

        val plan = BazarTransferPlanner.buildTransferPlan(groceryItems, existingBazar)

        // রুই মাছ should be inserted
        assertEquals(1, plan.itemsToInsert.size)
        assertEquals("রুই মাছ", plan.itemsToInsert[0].first.itemName)
        assertEquals("কেজি", plan.itemsToInsert[0].second)

        // রসুন (500 গ্রাম -> 0.5 কেজি) should be queued for update
        assertEquals(1, plan.itemsToUpdate.size)
        assertEquals(100L, plan.itemsToUpdate[0].first.id)
        assertEquals(0.5, plan.itemsToUpdate[0].second, 0.001)

        // পটল (গ্রাম vs পিস) flagged incompatible
        assertEquals(1, plan.incompatibleMatches.size)
        assertTrue(plan.incompatibleMatches[0].first.itemName == "পটল")
    }
}
