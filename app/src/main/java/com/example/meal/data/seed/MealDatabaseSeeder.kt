package com.example.meal.data.seed

import androidx.room.withTransaction
import com.example.data.db.AppDatabase
import com.example.meal.data.model.AiConfigurationEntity
import com.example.meal.data.model.CategoryType
import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodItemIngredientEntity
import com.example.meal.data.model.FoodType
import com.example.meal.data.model.IngredientEntity
import com.example.meal.data.model.MealSlot

object MealDatabaseSeeder {

    private data class SeedCategory(
        val name: String,
        val description: String,
        val categoryType: String,
        val mealSlot: String,
        val sortOrder: Int
    )

    private data class SeedFood(
        val itemCode: String,
        val categoryType: String,
        val name: String,
        val foodType: String,
        val isVegetarian: Boolean = true,
        val containsFish: Boolean = false,
        val containsMeat: Boolean = false,
        val containsEgg: Boolean = false,
        val isBhorta: Boolean = false,
        val isDal: Boolean = false,
        val isSkinFry: Boolean = false
    )

    private data class SeedRecipeItem(
        val ingredientName: String,
        val category: String,
        val quantity: Double,
        val unit: String
    )

    private val seedCategories = listOf(
        SeedCategory("সকালের খাবার", "সকালের নাস্তা ও ভাজি আইটেম (১৯টি)", CategoryType.BREAKFAST_NORMAL, MealSlot.BREAKFAST, 1),
        SeedCategory("ভর্তা আইটেম", "দুপুরের বিশেষ ভর্তা আইটেম (৭টি)", CategoryType.LUNCH_SHORT, MealSlot.LUNCH, 2),
        SeedCategory("ভাজি আইটেম", "দুপুরের শাক ও ভাজি আইটেম (১৩টি)", CategoryType.LUNCH_VEGETABLE, MealSlot.LUNCH, 3),
        SeedCategory("তরকারি আইটেম", "দুপুরের তরকারি আইটেম (২০টি)", CategoryType.LUNCH_CURRY, MealSlot.LUNCH, 4),
        SeedCategory("মাংস আইটেম", "দুপুরের মাংস আইটেম (৯টি)", CategoryType.LUNCH_MEAT, MealSlot.LUNCH, 5),
        SeedCategory("ডিম আইটেম", "দুপুরের ডিম আইটেম (১টি)", CategoryType.LUNCH_EGG, MealSlot.LUNCH, 6),
        SeedCategory("মাছ আইটেম", "দুপুরের মাছ আইটেম (১২টি)", CategoryType.LUNCH_FISH, MealSlot.LUNCH, 7),
        SeedCategory("সালাদ আইটেম", "দুপুরের সালাদ আইটেম (৩টি)", CategoryType.LUNCH_EXTRA, MealSlot.LUNCH, 8),
        SeedCategory("ডাল আইটেম", "দুপুরের ডাল আইটেম (১টি)", CategoryType.LUNCH_DAL, MealSlot.LUNCH, 9)
    )

    private val seedFoods = listOf(
        // ১. সকালের খাবার (Breakfast - 19 items)
        SeedFood("B01", CategoryType.BREAKFAST_NORMAL, "ডিম ভাজি", FoodType.BREAKFAST_SHORT, isVegetarian = false, containsEgg = true),
        SeedFood("B02", CategoryType.BREAKFAST_NORMAL, "দুধ দিয়ে রুটি", FoodType.BREAKFAST_SHORT, isVegetarian = true),
        SeedFood("B03", CategoryType.BREAKFAST_NORMAL, "হোটেল থেকে ডাল ভাজি", FoodType.BREAKFAST_SHORT, isVegetarian = true, isDal = false),
        SeedFood("B04", CategoryType.BREAKFAST_NORMAL, "ধাপড়া", FoodType.BREAKFAST_SHORT, isVegetarian = true),
        SeedFood("B05", CategoryType.BREAKFAST_NORMAL, "সেমাই", FoodType.BREAKFAST_SHORT, isVegetarian = true),
        SeedFood("B06", CategoryType.BREAKFAST_NORMAL, "সুজি", FoodType.BREAKFAST_SHORT, isVegetarian = true),
        SeedFood("B07", CategoryType.BREAKFAST_NORMAL, "কলা ঘণ্টো", FoodType.BREAKFAST_NORMAL, isVegetarian = true),
        SeedFood("B08", CategoryType.BREAKFAST_NORMAL, "আলু ঘণ্টো", FoodType.BREAKFAST_NORMAL, isVegetarian = true),
        SeedFood("B09", CategoryType.BREAKFAST_NORMAL, "আলু ভাজি", FoodType.BREAKFAST_NORMAL, isVegetarian = true),
        SeedFood("B10", CategoryType.BREAKFAST_NORMAL, "ধুন্দল ভাজি", FoodType.BREAKFAST_NORMAL, isVegetarian = true),
        SeedFood("B11", CategoryType.BREAKFAST_NORMAL, "ঢেঁড়স ভাজি", FoodType.BREAKFAST_NORMAL, isVegetarian = true),
        SeedFood("B12", CategoryType.BREAKFAST_NORMAL, "বরবটি আলু ভাজি", FoodType.BREAKFAST_NORMAL, isVegetarian = true),
        SeedFood("B13", CategoryType.BREAKFAST_NORMAL, "শিম আলু ভাজি", FoodType.BREAKFAST_NORMAL, isVegetarian = true),
        SeedFood("B14", CategoryType.BREAKFAST_NORMAL, "ডাল দিয়ে পালং শাক", FoodType.BREAKFAST_NORMAL, isVegetarian = true, isDal = false),
        SeedFood("B15", CategoryType.BREAKFAST_NORMAL, "পেঁপে ভাজি", FoodType.BREAKFAST_NORMAL, isVegetarian = true),
        SeedFood("B16", CategoryType.BREAKFAST_NORMAL, "বুটের ডাল", FoodType.BREAKFAST_LAZY, isVegetarian = true, isDal = true),
        SeedFood("B17", CategoryType.BREAKFAST_NORMAL, "রাতের তরকারি", FoodType.BREAKFAST_LAZY, isVegetarian = true),
        SeedFood("B18", CategoryType.BREAKFAST_NORMAL, "ডিম দিয়ে ভাত ভাজি", FoodType.BREAKFAST_LAZY, isVegetarian = false, containsEgg = true),
        SeedFood("B19", CategoryType.BREAKFAST_NORMAL, "আলু পরোটা", FoodType.BREAKFAST_SPECIAL, isVegetarian = true),

        // ২. দুপুরের খাবার (Lunch - 66 items)
        // A. ভর্তা আইটেম (৭টি) — BH07 মাছ ভর্তা has type BHORTA (containsFish = false)
        SeedFood("BH01", CategoryType.LUNCH_SHORT, "আলু ভর্তা", FoodType.BHORTA, isVegetarian = true, isBhorta = true),
        SeedFood("BH02", CategoryType.LUNCH_SHORT, "বেগুন ভর্তা", FoodType.BHORTA, isVegetarian = true, isBhorta = true),
        SeedFood("BH03", CategoryType.LUNCH_SHORT, "ডাল ভর্তা", FoodType.BHORTA, isVegetarian = true, isBhorta = true, isDal = true),
        SeedFood("BH04", CategoryType.LUNCH_SHORT, "পেঁপে ভর্তা", FoodType.BHORTA, isVegetarian = true, isBhorta = true),
        SeedFood("BH05", CategoryType.LUNCH_SHORT, "শিম ভর্তা", FoodType.BHORTA, isVegetarian = true, isBhorta = true),
        SeedFood("BH06", CategoryType.LUNCH_SHORT, "ওল ভর্তা", FoodType.BHORTA, isVegetarian = true, isBhorta = true),
        SeedFood("BH07", CategoryType.LUNCH_SHORT, "মাছ ভর্তা", FoodType.BHORTA, isVegetarian = false, containsFish = false, isBhorta = true),

        // B. ভাজি আইটেম (১৩টি) — F08 চামড়া ভাজি is rule-type VEG with isSkinFry = true (forbidden on Meat days)
        SeedFood("F01", CategoryType.LUNCH_VEGETABLE, "বরবটি", FoodType.VEGETABLE_FRY, isVegetarian = true),
        SeedFood("F02", CategoryType.LUNCH_VEGETABLE, "শিম", FoodType.VEGETABLE_FRY, isVegetarian = true),
        SeedFood("F03", CategoryType.LUNCH_VEGETABLE, "লালশাক", FoodType.VEGETABLE_FRY, isVegetarian = true),
        SeedFood("F04", CategoryType.LUNCH_VEGETABLE, "সবুজ শাক", FoodType.VEGETABLE_FRY, isVegetarian = true),
        SeedFood("F05", CategoryType.LUNCH_VEGETABLE, "পালং শাক", FoodType.VEGETABLE_FRY, isVegetarian = true),
        SeedFood("F06", CategoryType.LUNCH_VEGETABLE, "ভেন্ডি", FoodType.VEGETABLE_FRY, isVegetarian = true),
        SeedFood("F07", CategoryType.LUNCH_VEGETABLE, "পাতাকপি", FoodType.VEGETABLE_FRY, isVegetarian = true),
        SeedFood("F08", CategoryType.LUNCH_VEGETABLE, "চামড়া ভাজি", FoodType.VEGETABLE_FRY, isVegetarian = true, containsMeat = false, isSkinFry = true),
        SeedFood("F09", CategoryType.LUNCH_VEGETABLE, "পটল ভাজি", FoodType.VEGETABLE_FRY, isVegetarian = true),
        SeedFood("F10", CategoryType.LUNCH_VEGETABLE, "মিষ্টি কুমড়া ভাজি", FoodType.VEGETABLE_FRY, isVegetarian = true),
        SeedFood("F11", CategoryType.LUNCH_VEGETABLE, "কচুর পাতা ঘণ্ট", FoodType.VEGETABLE_FRY, isVegetarian = true),
        SeedFood("F12", CategoryType.LUNCH_VEGETABLE, "পাতাকপি-ডাল ভাজি", FoodType.VEGETABLE_FRY, isVegetarian = true),
        SeedFood("F13", CategoryType.LUNCH_VEGETABLE, "ফুলকপি-আলু ভাজি", FoodType.VEGETABLE_FRY, isVegetarian = true),

        // C. তরকারি আইটেম (২০টি) — C14/C15 are EGG, C20 মুড়ো ঘণ্টো is FISH curry
        SeedFood("C01", CategoryType.LUNCH_CURRY, "ফুলকপি", FoodType.CURRY, isVegetarian = true),
        SeedFood("C02", CategoryType.LUNCH_CURRY, "লাউ", FoodType.CURRY, isVegetarian = true),
        SeedFood("C03", CategoryType.LUNCH_CURRY, "বেগুন", FoodType.CURRY, isVegetarian = true),
        SeedFood("C04", CategoryType.LUNCH_CURRY, "মিচুড়ি", FoodType.CURRY, isVegetarian = true),
        SeedFood("C05", CategoryType.LUNCH_CURRY, "পটল", FoodType.CURRY, isVegetarian = true),
        SeedFood("C06", CategoryType.LUNCH_CURRY, "মিষ্টি কুমড়া", FoodType.CURRY, isVegetarian = true),
        SeedFood("C07", CategoryType.LUNCH_CURRY, "টমেটো", FoodType.CURRY, isVegetarian = true),
        SeedFood("C08", CategoryType.LUNCH_CURRY, "কচুর লতি", FoodType.CURRY, isVegetarian = true),
        SeedFood("C09", CategoryType.LUNCH_CURRY, "কচুর মুখি", FoodType.CURRY, isVegetarian = true),
        SeedFood("C10", CategoryType.LUNCH_CURRY, "ওল", FoodType.CURRY, isVegetarian = true),
        SeedFood("C11", CategoryType.LUNCH_CURRY, "পুঁইশাক", FoodType.CURRY, isVegetarian = true),
        SeedFood("C12", CategoryType.LUNCH_CURRY, "মিষ্টি কুমড়ার শাক", FoodType.CURRY, isVegetarian = true),
        SeedFood("C13", CategoryType.LUNCH_CURRY, "কাঁচা কলা", FoodType.CURRY, isVegetarian = true),
        SeedFood("C14", CategoryType.LUNCH_CURRY, "ডিম ডাল", FoodType.CURRY, isVegetarian = false, containsEgg = true, isDal = false),
        SeedFood("C15", CategoryType.LUNCH_CURRY, "ডিম আলু", FoodType.CURRY, isVegetarian = false, containsEgg = true),
        SeedFood("C16", CategoryType.LUNCH_CURRY, "পালং শাক", FoodType.CURRY, isVegetarian = true),
        SeedFood("C17", CategoryType.LUNCH_CURRY, "মেটে আলু", FoodType.CURRY, isVegetarian = true),
        SeedFood("C18", CategoryType.LUNCH_CURRY, "শিম", FoodType.CURRY, isVegetarian = true),
        SeedFood("C19", CategoryType.LUNCH_CURRY, "মুলা-বেগুন", FoodType.CURRY, isVegetarian = true),
        SeedFood("C20", CategoryType.LUNCH_CURRY, "মুড়ো ঘণ্টো", FoodType.CURRY, isVegetarian = false, containsFish = true),

        // D. মাংস আইটেম (৯টি)
        SeedFood("M01", CategoryType.LUNCH_MEAT, "গরুর মাংস", FoodType.MEAT, isVegetarian = false, containsMeat = true),
        SeedFood("M02", CategoryType.LUNCH_MEAT, "গরুর কলিজা", FoodType.MEAT, isVegetarian = false, containsMeat = true),
        SeedFood("M03", CategoryType.LUNCH_MEAT, "গরুর ফেফসা", FoodType.MEAT, isVegetarian = false, containsMeat = true),
        SeedFood("M04", CategoryType.LUNCH_MEAT, "গরুর মগজ", FoodType.MEAT, isVegetarian = false, containsMeat = true),
        SeedFood("M05", CategoryType.LUNCH_MEAT, "খাসির পা", FoodType.MEAT, isVegetarian = false, containsMeat = true),
        SeedFood("M06", CategoryType.LUNCH_MEAT, "ভুঁড়ি", FoodType.MEAT, isVegetarian = false, containsMeat = true),
        SeedFood("M07", CategoryType.LUNCH_MEAT, "ব্রয়লার মুরগি", FoodType.MEAT, isVegetarian = false, containsMeat = true),
        SeedFood("M08", CategoryType.LUNCH_MEAT, "সোনালী মুরগি", FoodType.MEAT, isVegetarian = false, containsMeat = true),
        SeedFood("M10", CategoryType.LUNCH_MEAT, "হাঁস", FoodType.MEAT, isVegetarian = false, containsMeat = true),

        // E. ডিম আইটেম (১টি)
        SeedFood("M09", CategoryType.LUNCH_EGG, "ডিম", FoodType.EGG, isVegetarian = false, containsEgg = true),

        // F. মাছ আইটেম (১২টি)
        SeedFood("FI02", CategoryType.LUNCH_FISH, "রুই", FoodType.FISH, isVegetarian = false, containsFish = true),
        SeedFood("FI03", CategoryType.LUNCH_FISH, "তেলাপিয়া", FoodType.FISH, isVegetarian = false, containsFish = true),
        SeedFood("FI04", CategoryType.LUNCH_FISH, "টাকি", FoodType.FISH, isVegetarian = false, containsFish = true),
        SeedFood("FI05", CategoryType.LUNCH_FISH, "চিংড়ি", FoodType.FISH, isVegetarian = false, containsFish = true),
        SeedFood("FI06", CategoryType.LUNCH_FISH, "পাবদা", FoodType.FISH, isVegetarian = false, containsFish = true),
        SeedFood("FI07", CategoryType.LUNCH_FISH, "পুটি", FoodType.FISH, isVegetarian = false, containsFish = true),
        SeedFood("FI08", CategoryType.LUNCH_FISH, "বাটা", FoodType.FISH, isVegetarian = false, containsFish = true),
        SeedFood("FI09", CategoryType.LUNCH_FISH, "বেলে", FoodType.FISH, isVegetarian = false, containsFish = true),
        SeedFood("FI10", CategoryType.LUNCH_FISH, "টেংরা", FoodType.FISH, isVegetarian = false, containsFish = true),
        SeedFood("FI11", CategoryType.LUNCH_FISH, "পাকাল", FoodType.FISH, isVegetarian = false, containsFish = true),
        SeedFood("FI12", CategoryType.LUNCH_FISH, "জিয়েল", FoodType.FISH, isVegetarian = false, containsFish = true),
        SeedFood("FI13", CategoryType.LUNCH_FISH, "ইলিশ", FoodType.FISH, isVegetarian = false, containsFish = true),

        // G. সালাদ আইটেম (৩টি)
        SeedFood("S01", CategoryType.LUNCH_EXTRA, "শসা", FoodType.SALAD, isVegetarian = true),
        SeedFood("S02", CategoryType.LUNCH_EXTRA, "গাজর", FoodType.SALAD, isVegetarian = true),
        SeedFood("S03", CategoryType.LUNCH_EXTRA, "লেবু", FoodType.SALAD, isVegetarian = true),

        // H. ডাল আইটেম (১টি)
        SeedFood("D01", CategoryType.LUNCH_DAL, "ডাল রান্না", FoodType.DAL, isVegetarian = true, isDal = true)
    )

    private val legacyDefaultRecipes: Map<String, List<SeedRecipeItem>> = mapOf(
        "ডিম ভাজি" to listOf(
            SeedRecipeItem("ডিম", "ডিম", 4.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 50.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "আলু ভাজি" to listOf(
            SeedRecipeItem("আলু", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 50.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 40.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "আলু পরোটা" to listOf(
            SeedRecipeItem("আটা", "ডাল ও চাল", 300.0, "গ্রাম"),
            SeedRecipeItem("আলু", "শাকসবজি", 250.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 50.0, "মিলি")
        ),
        "আলু ভর্তা" to listOf(
            SeedRecipeItem("আলু", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 60.0, "গ্রাম"),
            SeedRecipeItem("শুকনা মরিচ", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("সরিষার তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "বেগুন ভর্তা" to listOf(
            SeedRecipeItem("বেগুন", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 60.0, "গ্রাম"),
            SeedRecipeItem("ধনিয়া পাতা", "মসলা", 20.0, "গ্রাম"),
            SeedRecipeItem("সরিষার তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "ডাল ভর্তা" to listOf(
            SeedRecipeItem("মসুর ডাল", "ডাল ও চাল", 150.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 15.0, "গ্রাম"),
            SeedRecipeItem("সরিষার তেল", "তেল-চিনি-লবণ", 20.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "ডাল রান্না" to listOf(
            SeedRecipeItem("মসুর ডাল", "ডাল ও চাল", 200.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 15.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 20.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "রুই" to listOf(
            SeedRecipeItem("রুই মাছ", "মাছ", 1.0, "কেজি"),
            SeedRecipeItem("পেয়াজ", "মসলা", 100.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 60.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 10.0, "গ্রাম")
        ),
        "তেলাপিয়া" to listOf(
            SeedRecipeItem("তেলাপিয়া মাছ", "মাছ", 750.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 80.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 8.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 50.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 8.0, "গ্রাম")
        ),
        "ইলিশ" to listOf(
            SeedRecipeItem("ইলিশ মাছ", "মাছ", 1.0, "কেজি"),
            SeedRecipeItem("পেয়াজ", "মসলা", 80.0, "গ্রাম"),
            SeedRecipeItem("সরিষার তেল", "তেল-চিনি-লবণ", 60.0, "মিলি"),
            SeedRecipeItem("হলুদ", "মসলা", 8.0, "গ্রাম"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 8.0, "গ্রাম")
        ),
        "গরুর মাংস" to listOf(
            SeedRecipeItem("গরুর মাংস", "মাংস", 1.0, "কেজি"),
            SeedRecipeItem("পেয়াজ", "মসলা", 250.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 15.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 80.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 12.0, "গ্রাম")
        ),
        "ব্রয়লার মুরগি" to listOf(
            SeedRecipeItem("ব্রয়লার মুরগি", "মাংস", 1.0, "কেজি"),
            SeedRecipeItem("পেয়াজ", "মসলা", 200.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 25.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 25.0, "গ্রাম"),
            SeedRecipeItem("আলু", "শাকসবজি", 300.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 70.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 10.0, "গ্রাম")
        ),
        "সোনালী মুরগি" to listOf(
            SeedRecipeItem("সোনালী মুরগি", "মাংস", 1.0, "কেজি"),
            SeedRecipeItem("পেয়াজ", "মসলা", 200.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 25.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 25.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 70.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 10.0, "গ্রাম")
        ),
        "ডিম" to listOf(
            SeedRecipeItem("ডিম", "ডিম", 6.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 100.0, "গ্রাম"),
            SeedRecipeItem("আলু", "শাকসবজি", 250.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 45.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 8.0, "গ্রাম")
        ),
        "ডিম ডাল" to listOf(
            SeedRecipeItem("ডিম", "ডিম", 4.0, "পিস"),
            SeedRecipeItem("মসুর ডাল", "ডাল ও চাল", 150.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 40.0, "মিলি")
        ),
        "ডিম আলু" to listOf(
            SeedRecipeItem("ডিম", "ডিম", 4.0, "পিস"),
            SeedRecipeItem("আলু", "শাকসবজি", 300.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 40.0, "মিলি")
        ),
        "ফুলকপি" to listOf(
            SeedRecipeItem("ফুলকপি", "শাকসবজি", 1.0, "পিস"),
            SeedRecipeItem("আলু", "শাকসবজি", 250.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 60.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 40.0, "মিলি")
        ),
        "লাউ" to listOf(
            SeedRecipeItem("লাউ", "শাকসবজি", 1.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 50.0, "গ্রাম"),
            SeedRecipeItem("ধনিয়া পাতা", "মসলা", 20.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি")
        ),
        "বেগুন" to listOf(
            SeedRecipeItem("বেগুন", "শাকসবজি", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 60.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 40.0, "মিলি")
        ),
        "ভেন্ডি" to listOf(
            SeedRecipeItem("ভেন্ডি", "শাকসবজি", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 60.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি")
        ),
        "পটল" to listOf(
            SeedRecipeItem("পটল", "শাকসবজি", 500.0, "গ্রাম"),
            SeedRecipeItem("আলু", "শাকসবজি", 250.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 60.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 40.0, "মিলি")
        ),
        "মিষ্টি কুমড়া" to listOf(
            SeedRecipeItem("মিষ্টি কুমড়া", "শাকসবজি", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 50.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি")
        ),
        "বরবটি" to listOf(
            SeedRecipeItem("বরবটি", "শাকসবজি", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 50.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি")
        ),
        "শিম" to listOf(
            SeedRecipeItem("শিম", "শাকসবজি", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 50.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি")
        )
    )

    // Default Bangladeshi recipes per 4 servings calibrated to monthly Bazar budgets (e.g., পেয়াজ ≤ ৬ কেজি)
    private val defaultRecipes: Map<String, List<SeedRecipeItem>> = mapOf(
        // ১. সকালের খাবার (১৯টি)
        "ডিম ভাজি" to listOf(
            SeedRecipeItem("ডিম", "ডিম", 4.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 4.0, "গ্রাম")
        ),
        "দুধ দিয়ে রুটি" to listOf(
            SeedRecipeItem("আটা", "ডাল ও চাল", 250.0, "গ্রাম"),
            SeedRecipeItem("দুধ", "অন্যান্য", 500.0, "মিলি"),
            SeedRecipeItem("চিনি", "তেল-চিনি-লবণ", 30.0, "গ্রাম")
        ),
        "হোটেল থেকে ডাল ভাজি" to listOf(
            SeedRecipeItem("ছোলার ডাল", "ডাল ও চাল", 60.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 20.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 15.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 4.0, "গ্রাম")
        ),
        "ধাপড়া" to listOf(
            SeedRecipeItem("আটা", "ডাল ও চাল", 250.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 25.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "সেমাই" to listOf(
            SeedRecipeItem("সেমাই", "নাস্তা", 1.0, "প্যাকেট"),
            SeedRecipeItem("দুধ", "অন্যান্য", 500.0, "মিলি"),
            SeedRecipeItem("চিনি", "তেল-চিনি-লবণ", 50.0, "গ্রাম")
        ),
        "সুজি" to listOf(
            SeedRecipeItem("সুজি", "নাস্তা", 250.0, "গ্রাম"),
            SeedRecipeItem("দুধ", "অন্যান্য", 500.0, "মিলি"),
            SeedRecipeItem("চিনি", "তেল-চিনি-লবণ", 50.0, "গ্রাম")
        ),
        "কলা ঘণ্টো" to listOf(
            SeedRecipeItem("কাঁচা কলা", "শাকসবজি", 2.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "আলু ঘণ্টো" to listOf(
            SeedRecipeItem("আলু", "শাকসবজি", 280.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "আলু ভাজি" to listOf(
            SeedRecipeItem("আলু", "শাকসবজি", 280.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "ধুন্দল ভাজি" to listOf(
            SeedRecipeItem("ধুন্দল", "শাকসবজি", 450.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 25.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "ঢেঁড়স ভাজি" to listOf(
            SeedRecipeItem("ভেন্ডি", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 4.0, "গ্রাম")
        ),
        "বরবটি আলু ভাজি" to listOf(
            SeedRecipeItem("বরবটি", "শাকসবজি", 300.0, "গ্রাম"),
            SeedRecipeItem("আলু", "শাকসবজি", 120.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "শিম আলু ভাজি" to listOf(
            SeedRecipeItem("শিম", "শাকসবজি", 300.0, "গ্রাম"),
            SeedRecipeItem("আলু", "শাকসবজি", 120.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "ডাল দিয়ে পালং শাক" to listOf(
            SeedRecipeItem("পালং শাক", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("মসুর ডাল", "ডাল ও চাল", 25.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 25.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 20.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 4.0, "গ্রাম")
        ),
        "পেঁপে ভাজি" to listOf(
            SeedRecipeItem("কাঁচা পেঁপে", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 25.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "বুটের ডাল" to listOf(
            SeedRecipeItem("ছোলার ডাল", "ডাল ও চাল", 150.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "রাতের তরকারি" to listOf(
            SeedRecipeItem("আলু", "শাকসবজি", 120.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 20.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 15.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 4.0, "গ্রাম")
        ),
        "ডিম দিয়ে ভাত ভাজি" to listOf(
            SeedRecipeItem("ডিম", "ডিম", 3.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 4.0, "গ্রাম")
        ),
        "আলু পরোটা" to listOf(
            SeedRecipeItem("আটা", "ডাল ও চাল", 300.0, "গ্রাম"),
            SeedRecipeItem("আলু", "শাকসবজি", 200.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 25.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 40.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),

        // ২. দুপুরের ভর্তা (৭টি)
        "আলু ভর্তা" to listOf(
            SeedRecipeItem("আলু", "শাকসবজি", 300.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("শুকনা মরিচ", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("সরিষার তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "বেগুন ভর্তা" to listOf(
            SeedRecipeItem("বেগুন", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("ধনিয়া পাতা", "মসলা", 20.0, "গ্রাম"),
            SeedRecipeItem("সরিষার তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "ডাল ভর্তা" to listOf(
            SeedRecipeItem("মসুর ডাল", "ডাল ও চাল", 50.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("সরিষার তেল", "তেল-চিনি-লবণ", 20.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "পেঁপে ভর্তা" to listOf(
            SeedRecipeItem("কাঁচা পেঁপে", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("সরিষার তেল", "তেল-চিনি-লবণ", 20.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "শিম ভর্তা" to listOf(
            SeedRecipeItem("শিম", "শাকসবজি", 300.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 15.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 4.0, "গ্রাম")
        ),
        "ওল ভর্তা" to listOf(
            SeedRecipeItem("ওল", "শাকসবজি", 350.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 15.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 4.0, "গ্রাম")
        ),
        "মাছ ভর্তা" to listOf(
            SeedRecipeItem("টাকি", "মাছ", 300.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 45.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 20.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),

        // ৩. দুপুরের ভাজি ও শাক (১৩টি)
        "বরবটি" to listOf(
            SeedRecipeItem("বরবটি", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "শিম" to listOf(
            SeedRecipeItem("শিম", "শাকসবজি", 450.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 35.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "লালশাক" to listOf(
            SeedRecipeItem("লালশাক", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 20.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 4.0, "গ্রাম")
        ),
        "সবুজ শাক" to listOf(
            SeedRecipeItem("সবুজ শাক", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 20.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 4.0, "গ্রাম")
        ),
        "পালং শাক" to listOf(
            SeedRecipeItem("পালং শাক", "শাকসবজি", 450.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 35.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "ভেন্ডি" to listOf(
            SeedRecipeItem("ভেন্ডি", "শাকসবজি", 450.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "পাতাকপি" to listOf(
            SeedRecipeItem("পাতাকপি", "শাকসবজি", 0.5, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "চামড়া ভাজি" to listOf(
            SeedRecipeItem("আলু", "শাকসবজি", 100.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 20.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "পটল ভাজি" to listOf(
            SeedRecipeItem("পটল", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "মিষ্টি কুমড়া ভাজি" to listOf(
            SeedRecipeItem("মিষ্টি কুমড়া", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "কচুর পাতা ঘণ্ট" to listOf(
            SeedRecipeItem("কচুর পাতা", "শাকসবজি", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 12.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "পাতাকপি-ডাল ভাজি" to listOf(
            SeedRecipeItem("পাতাকপি", "শাকসবজি", 0.5, "পিস"),
            SeedRecipeItem("মুগডাল", "ডাল ও চাল", 25.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "ফুলকপি-আলু ভাজি" to listOf(
            SeedRecipeItem("ফুলকপি", "শাকসবজি", 0.5, "পিস"),
            SeedRecipeItem("আলু", "শাকসবজি", 150.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),

        // ৪. দুপুরের তরকারি (২০টি; পালং শাক ও শিম ভাজির সাথে শেয়ার্ড)
        "ফুলকপি" to listOf(
            SeedRecipeItem("ফুলকপি", "শাকসবজি", 1.0, "পিস"),
            SeedRecipeItem("আলু", "শাকসবজি", 150.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "লাউ" to listOf(
            SeedRecipeItem("লাউ", "শাকসবজি", 1.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("ধনিয়া পাতা", "মসলা", 20.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "বেগুন" to listOf(
            SeedRecipeItem("বেগুন", "শাকসবজি", 450.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "মিচুড়ি" to listOf(
            SeedRecipeItem("মিচুড়ি", "শাকসবজি", 450.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 35.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "পটল" to listOf(
            SeedRecipeItem("পটল", "শাকসবজি", 450.0, "গ্রাম"),
            SeedRecipeItem("আলু", "শাকসবজি", 150.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "মিষ্টি কুমড়া" to listOf(
            SeedRecipeItem("মিষ্টি কুমড়া", "শাকসবজি", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "টমেটো" to listOf(
            SeedRecipeItem("টমেটো", "শাকসবজি", 450.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 35.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 8.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "কচুর লতি" to listOf(
            SeedRecipeItem("কচুর লতি", "শাকসবজি", 450.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 12.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "কচুর মুখি" to listOf(
            SeedRecipeItem("কচুর মুখি", "শাকসবজি", 450.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "ওল" to listOf(
            SeedRecipeItem("ওল", "শাকসবজি", 450.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "পুঁইশাক" to listOf(
            SeedRecipeItem("পুঁইশাক", "শাকসবজি", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 35.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "মিষ্টি কুমড়ার শাক" to listOf(
            SeedRecipeItem("মিষ্টি কুমড়ার শাক", "শাকসবজি", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 35.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 25.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 5.0, "গ্রাম")
        ),
        "কাঁচা কলা" to listOf(
            SeedRecipeItem("কাঁচা কলা", "শাকসবজি", 2.0, "পিস"),
            SeedRecipeItem("আলু", "শাকসবজি", 120.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "ডিম ডাল" to listOf(
            SeedRecipeItem("ডিম", "ডিম", 4.0, "পিস"),
            SeedRecipeItem("মসুর ডাল", "ডাল ও চাল", 50.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 45.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "ডিম আলু" to listOf(
            SeedRecipeItem("ডিম", "ডিম", 4.0, "পিস"),
            SeedRecipeItem("আলু", "শাকসবজি", 220.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 45.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "মেটে আলু" to listOf(
            SeedRecipeItem("মেটে আলু", "শাকসবজি", 450.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 8.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "মুলা-বেগুন" to listOf(
            SeedRecipeItem("মুলা", "শাকসবজি", 250.0, "গ্রাম"),
            SeedRecipeItem("বেগুন", "শাকসবজি", 250.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 40.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 30.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "মুড়ো ঘণ্টো" to listOf(
            SeedRecipeItem("মুগডাল", "ডাল ও চাল", 120.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 50.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 8.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),

        // ৫. মাংস আইটেম (৯টি)
        "গরুর মাংস" to listOf(
            SeedRecipeItem("গরুর মাংস", "মাংস", 1.0, "কেজি"),
            SeedRecipeItem("পেয়াজ", "মসলা", 140.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 20.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 20.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 8.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 6.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 50.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 10.0, "গ্রাম")
        ),
        "গরুর কলিজা" to listOf(
            SeedRecipeItem("গরুর কলিজা", "মাংস", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 130.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 15.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 20.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 7.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 45.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 8.0, "গ্রাম")
        ),
        "গরুর ফেফসা" to listOf(
            SeedRecipeItem("গরুর ফেফসা", "মাংস", 750.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 130.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 15.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 20.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 7.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 45.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 8.0, "গ্রাম")
        ),
        "গরুর মগজ" to listOf(
            SeedRecipeItem("গরুর মগজ", "মাংস", 1.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 100.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 15.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 40.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 7.0, "গ্রাম")
        ),
        "খাসির পা" to listOf(
            SeedRecipeItem("খাসির পা", "মাংস", 4.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 130.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 20.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 25.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 8.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 40.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 9.0, "গ্রাম")
        ),
        "ভুঁড়ি" to listOf(
            SeedRecipeItem("ভুঁড়ি", "মাংস", 750.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 140.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 20.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 25.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 8.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 6.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 45.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 9.0, "গ্রাম")
        ),
        "ব্রয়লার মুরগি" to listOf(
            SeedRecipeItem("ব্রয়লার মুরগি", "মাংস", 1.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 115.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 15.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 15.0, "গ্রাম"),
            SeedRecipeItem("আলু", "শাকসবজি", 200.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 6.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 45.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 9.0, "গ্রাম")
        ),
        "সোনালী মুরগি" to listOf(
            SeedRecipeItem("সোনালী মুরগি", "মাংস", 1.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 115.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 15.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 15.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 6.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 45.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 9.0, "গ্রাম")
        ),
        "হাঁস" to listOf(
            SeedRecipeItem("হাঁস", "মাংস", 1.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 140.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 20.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 25.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 8.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 6.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 45.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 10.0, "গ্রাম")
        ),

        // ৬. ডিম আইটেম (১টি)
        "ডিম" to listOf(
            SeedRecipeItem("ডিম", "ডিম", 6.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 50.0, "গ্রাম"),
            SeedRecipeItem("আলু", "শাকসবজি", 180.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 7.0, "গ্রাম")
        ),

        // ৭. মাছ আইটেম (১২টি)
        "রুই" to listOf(
            SeedRecipeItem("রুই মাছ", "মাছ", 4.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 55.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 40.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 7.0, "গ্রাম")
        ),
        "তেলাপিয়া" to listOf(
            SeedRecipeItem("তেলাপিয়া মাছ", "মাছ", 750.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 55.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 7.0, "গ্রাম")
        ),
        "টাকি" to listOf(
            SeedRecipeItem("টাকি", "মাছ", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 55.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 12.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 7.0, "গ্রাম")
        ),
        "চিংড়ি" to listOf(
            SeedRecipeItem("চিংড়ি", "মাছ", 350.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 55.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "পাবদা" to listOf(
            SeedRecipeItem("পাবদা", "মাছ", 450.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 55.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "পুটি" to listOf(
            SeedRecipeItem("পুটি", "মাছ", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 50.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "বাটা" to listOf(
            SeedRecipeItem("বাটা", "মাছ", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 55.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "বেলে" to listOf(
            SeedRecipeItem("বেলে", "মাছ", 400.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 50.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "টেংরা" to listOf(
            SeedRecipeItem("টেংরা", "মাছ", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 55.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 6.0, "গ্রাম")
        ),
        "পাকাল" to listOf(
            SeedRecipeItem("পাকাল", "মাছ", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 55.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 12.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("ধনে গুড়া", "মসলা", 2.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 40.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 7.0, "গ্রাম")
        ),
        "জিয়েল" to listOf(
            SeedRecipeItem("জিয়েল", "মাছ", 500.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 55.0, "গ্রাম"),
            SeedRecipeItem("আদা", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("জিরা", "মসলা", 4.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 35.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 7.0, "গ্রাম")
        ),
        "ইলিশ" to listOf(
            SeedRecipeItem("ইলিশ মাছ", "মাছ", 4.0, "পিস"),
            SeedRecipeItem("পেয়াজ", "মসলা", 55.0, "গ্রাম"),
            SeedRecipeItem("সরিষার তেল", "তেল-চিনি-লবণ", 45.0, "মিলি"),
            SeedRecipeItem("হলুদ", "মসলা", 5.0, "গ্রাম"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 7.0, "গ্রাম")
        ),

        // ৮. সালাদ আইটেম (৩টি)
        "শসা" to listOf(SeedRecipeItem("শসা", "শাকসবজি", 300.0, "গ্রাম")),
        "গাজর" to listOf(SeedRecipeItem("গাজর", "শাকসবজি", 250.0, "গ্রাম")),
        "লেবু" to listOf(SeedRecipeItem("লেবু", "শাকসবজি", 4.0, "পিস")),

        // ৯. ডাল আইটেম (১টি)
        "ডাল রান্না" to listOf(
            SeedRecipeItem("মসুর ডাল", "ডাল ও চাল", 30.0, "গ্রাম"),
            SeedRecipeItem("পেয়াজ", "মসলা", 30.0, "গ্রাম"),
            SeedRecipeItem("রসুন", "মসলা", 10.0, "গ্রাম"),
            SeedRecipeItem("হলুদ", "মসলা", 3.0, "গ্রাম"),
            SeedRecipeItem("সয়াবিন তেল", "তেল-চিনি-লবণ", 15.0, "মিলি"),
            SeedRecipeItem("লবণ", "তেল-চিনি-লবণ", 4.0, "গ্রাম")
        )
    )

    suspend fun ensureSeeded(db: AppDatabase) {
        val foodDao = db.foodDao()
        val aiDao = db.aiConfigDao()

        db.withTransaction {
            if (aiDao.getConfigSync() == null) {
                aiDao.upsertConfig(AiConfigurationEntity())
            }

            if (foodDao.getCategoryCount() == 0) {
                seedFreshCatalog(db)
            } else {
                upgradeLegacyCatalogIfNeeded(db)
                upgradeCatalogTo85IfNeeded(db)
                backfillAndCalibrateAllSeededRecipes(db)
            }
            upgradeIngredientsCategoriesIfNeeded(db)
        }
    }

    private suspend fun seedFreshCatalog(db: AppDatabase) {
        val foodDao = db.foodDao()
        val categoryIdByType = mutableMapOf<String, Long>()
        for (cat in seedCategories) {
            val id = foodDao.insertCategory(
                FoodCategoryEntity(
                    name = cat.name,
                    description = cat.description,
                    categoryType = cat.categoryType,
                    mealSlot = cat.mealSlot,
                    sortOrder = cat.sortOrder,
                    isActive = true
                )
            )
            categoryIdByType[cat.categoryType] = id
        }

        val foodIdsByNameAndCat = mutableMapOf<Pair<String, String>, Long>()
        for (f in seedFoods) {
            val catId = categoryIdByType[f.categoryType] ?: continue
            val id = foodDao.insertFoodItem(
                FoodItemEntity(
                    name = f.name,
                    categoryId = catId,
                    foodType = f.foodType,
                    isVegetarian = f.isVegetarian,
                    containsFish = f.containsFish,
                    containsMeat = f.containsMeat,
                    containsEgg = f.containsEgg,
                    isBhorta = f.isBhorta,
                    isDal = f.isDal,
                    isSkinFry = f.isSkinFry,
                    isActive = true,
                    itemCode = f.itemCode
                )
            )
            foodIdsByNameAndCat[f.name to f.categoryType] = id
        }

        insertDefaultRecipes(db, foodIdsByNameAndCat)
    }

    private suspend fun upgradeLegacyCatalogIfNeeded(db: AppDatabase) {
        val foodDao = db.foodDao()
        val existingCats = foodDao.getAllCategoriesSync()
        val isLegacyLayout = existingCats.any { it.name == "সকালের শর্ট টাইম খাবার" } &&
            existingCats.none { it.name == "সকালের খাবার" }
        if (!isLegacyLayout) return

        // Reconcile existing 9 legacy categories cleanly
        val breakfastMain = existingCats.find { it.categoryType == CategoryType.BREAKFAST_NORMAL }
            ?: existingCats.firstOrNull { it.mealSlot == MealSlot.BREAKFAST }?.also {
                foodDao.updateCategory(it.copy(categoryType = CategoryType.BREAKFAST_NORMAL))
            }
        val breakfastMainId = breakfastMain?.id

        if (breakfastMainId != null) {
            val legacyBreakfastCats = existingCats.filter {
                it.mealSlot == MealSlot.BREAKFAST && it.id != breakfastMainId
            }
            for (oldCat in legacyBreakfastCats) {
                foodDao.reassignCategory(oldCat.id, breakfastMainId)
                foodDao.deleteCategory(oldCat)
            }
        }

        val refreshedCats = foodDao.getAllCategoriesSync()
        val categoryIdByType = mutableMapOf<String, Long>()
        for (seedCat in seedCategories) {
            val match = refreshedCats.find { it.categoryType == seedCat.categoryType }
            if (match != null) {
                foodDao.updateCategory(
                    match.copy(
                        name = seedCat.name,
                        description = seedCat.description,
                        mealSlot = seedCat.mealSlot,
                        sortOrder = seedCat.sortOrder
                    )
                )
                categoryIdByType[seedCat.categoryType] = match.id
            } else {
                val id = foodDao.insertCategory(
                    FoodCategoryEntity(
                        name = seedCat.name,
                        description = seedCat.description,
                        categoryType = seedCat.categoryType,
                        mealSlot = seedCat.mealSlot,
                        sortOrder = seedCat.sortOrder,
                        isActive = true
                    )
                )
                categoryIdByType[seedCat.categoryType] = id
            }
        }

        // Rename legacy combined dish names & remove deprecated placeholders not in updated list
        val renames = mapOf(
            "সেমাই/সুজি" to "সেমাই",
            "বুটের ডাল রান্না করে রাখা" to "বুটের ডাল",
            "রাতের তরকারি রেখে দেওয়া" to "রাতের তরকারি",
            "লালশাক / সবুজ শাক / পালং শাক" to "লালশাক",
            "পুঁইশাক / মিষ্টি কুমড়ার শাক" to "পুঁইশাক",
            "কাঁচা/পাকা টমেটো" to "__REMOVE_DUPLICATE_TOMATO__",
            "ডিম ডাল/আলু" to "ডিম ডাল",
            "মুলা/বেগুন" to "মুলা-বেগুন",
            "গরুর কলিজা/ফেফসা" to "গরুর কলিজা",
            "মুরগি" to "ব্রয়লার মুরগি",
            "চ্যাং/টাকি" to "টাকি",
            "পাকান" to "পাকাল",
            "চাওমিন বানিয়ে রাখা" to "__REMOVE_LEGACY__",
            "আলু" to "__REMOVE_LEGACY__",
            "ধনিয়া পাতা" to "__REMOVE_LEGACY__"
        )

        val currentFoods = foodDao.getAllFoodItemsSync()
        for (item in currentFoods) {
            val targetName = renames[item.name] ?: continue
            if (targetName.startsWith("__REMOVE")) {
                foodDao.deleteFoodItem(item)
            } else {
                foodDao.updateFoodItem(item.copy(name = targetName))
            }
        }

        // Move legacy "ডাল রান্না" into LUNCH_DAL if it existed
        val dalCatId = categoryIdByType[CategoryType.LUNCH_DAL]
        if (dalCatId != null) {
            foodDao.getAllFoodItemsSync()
                .filter { it.name == "ডাল রান্না" }
                .forEach {
                    foodDao.updateFoodItem(
                        it.copy(
                            categoryId = dalCatId,
                            foodType = FoodType.DAL,
                            isDal = true,
                            isVegetarian = true,
                            itemCode = "D01"
                        )
                    )
                }
        }
    }

    /**
     * Idempotent in-place migration from the 6-category / 84-item v3 catalog (or partially upgraded legacy catalog)
     * to the 9-category / 85-item catalog:
     * - Splits LUNCH_PROTEIN into LUNCH_MEAT, LUNCH_EGG, LUNCH_FISH (preserving IDs, recipes, and user isActive states).
     * - Moves "মুড়ো ঘণ্টো" into LUNCH_CURRY as C20 (foodType = CURRY, containsFish = true).
     * - Updates rules flags for "মাছ ভর্তা" (BH07), "চামড়া ভাজি" (F08), B03, B14, C14.
     * - Creates LUNCH_DAL + "ডাল রান্না" (D01) and backfills itemCode on all seeded items.
     */
    private suspend fun upgradeCatalogTo85IfNeeded(db: AppDatabase) {
        val foodDao = db.foodDao()
        val existingCats = foodDao.getAllCategoriesSync()
        val existingFoods = foodDao.getAllFoodItemsSync()

        val allSeededCodesPresent = seedFoods.all { sf ->
            existingFoods.any { it.itemCode == sf.itemCode }
        }
        val hasSeparateDalCategory = existingCats.any { it.categoryType == CategoryType.LUNCH_DAL }
        val hasOldProteinCategory = existingCats.any { it.categoryType == CategoryType.LUNCH_PROTEIN }
        val muroInCurry = existingFoods.any {
            it.name == "মুড়ো ঘণ্টো" && it.itemCode == "C20" && it.foodType == FoodType.CURRY && it.containsFish
        }
        if (allSeededCodesPresent && hasSeparateDalCategory && !hasOldProteinCategory && muroInCurry) {
            return
        }

        val categoryIdByType = mutableMapOf<String, Long>()
        for (seedCat in seedCategories) {
            val match = existingCats.find { it.categoryType == seedCat.categoryType }
            if (match != null) {
                if (match.name != seedCat.name ||
                    match.description != seedCat.description ||
                    match.mealSlot != seedCat.mealSlot ||
                    match.sortOrder != seedCat.sortOrder
                ) {
                    foodDao.updateCategory(
                        match.copy(
                            name = seedCat.name,
                            description = seedCat.description,
                            mealSlot = seedCat.mealSlot,
                            sortOrder = seedCat.sortOrder
                        )
                    )
                }
                categoryIdByType[seedCat.categoryType] = match.id
            } else {
                val id = foodDao.insertCategory(
                    FoodCategoryEntity(
                        name = seedCat.name,
                        description = seedCat.description,
                        categoryType = seedCat.categoryType,
                        mealSlot = seedCat.mealSlot,
                        sortOrder = seedCat.sortOrder,
                        isActive = true
                    )
                )
                categoryIdByType[seedCat.categoryType] = id
            }
        }

        val legacyProteinCat = existingCats.find { it.categoryType == CategoryType.LUNCH_PROTEIN }
        val refreshedFoods = foodDao.getAllFoodItemsSync()
        val catTypeById = categoryIdByType.entries.associate { (k, v) -> v to k }.toMutableMap()
        if (legacyProteinCat != null) {
            catTypeById[legacyProteinCat.id] = CategoryType.LUNCH_PROTEIN
        }

        // Match each SeedFood to an existing row (by itemCode or name + compatible category)
        val matchedIds = mutableSetOf<Long>()
        val foodIdsByNameAndCat = mutableMapOf<Pair<String, String>, Long>()

        for (sf in seedFoods) {
            val targetCatId = categoryIdByType[sf.categoryType] ?: continue
            val existing = refreshedFoods.find { it.itemCode == sf.itemCode && it.id !in matchedIds }
                ?: refreshedFoods.find { f ->
                    if (f.id in matchedIds || f.name != sf.name) return@find false
                    val fCatType = catTypeById[f.categoryId]
                    when {
                        fCatType == sf.categoryType -> true
                        sf.categoryType in listOf(CategoryType.LUNCH_MEAT, CategoryType.LUNCH_EGG, CategoryType.LUNCH_FISH) &&
                            fCatType == CategoryType.LUNCH_PROTEIN -> true
                        sf.name == "মুড়ো ঘণ্টো" && fCatType in listOf(CategoryType.LUNCH_PROTEIN, CategoryType.LUNCH_FISH) -> true
                        else -> false
                    }
                }
                // Fallback by unique name (e.g. legacy "ডাল রান্না" stored under veg)
                ?: if (sf.name == "ডাল রান্না") {
                    refreshedFoods.find { it.name == "ডাল রান্না" && it.id !in matchedIds }
                } else {
                    null
                }

            if (existing != null) {
                matchedIds.add(existing.id)
                val updated = existing.copy(
                    categoryId = targetCatId,
                    foodType = sf.foodType,
                    isVegetarian = sf.isVegetarian,
                    containsFish = sf.containsFish,
                    containsMeat = sf.containsMeat,
                    containsEgg = sf.containsEgg,
                    isBhorta = sf.isBhorta,
                    isDal = sf.isDal,
                    isSkinFry = sf.isSkinFry,
                    itemCode = sf.itemCode
                    // Intentionally preserve existing.isActive (user checklist selection)
                )
                if (updated != existing) {
                    foodDao.updateFoodItem(updated)
                }
                foodIdsByNameAndCat[sf.name to sf.categoryType] = existing.id
            } else {
                val id = foodDao.insertFoodItem(
                    FoodItemEntity(
                        name = sf.name,
                        categoryId = targetCatId,
                        foodType = sf.foodType,
                        isVegetarian = sf.isVegetarian,
                        containsFish = sf.containsFish,
                        containsMeat = sf.containsMeat,
                        containsEgg = sf.containsEgg,
                        isBhorta = sf.isBhorta,
                        isDal = sf.isDal,
                        isSkinFry = sf.isSkinFry,
                        isActive = true,
                        itemCode = sf.itemCode
                    )
                )
                matchedIds.add(id)
                foodIdsByNameAndCat[sf.name to sf.categoryType] = id
            }
        }

        // Remove legacy LUNCH_PROTEIN category if no custom items remain inside it
        if (legacyProteinCat != null && foodDao.getFoodCountForCategory(legacyProteinCat.id) == 0) {
            foodDao.deleteCategory(legacyProteinCat)
        }

        insertDefaultRecipes(db, foodIdsByNameAndCat)
    }

    private suspend fun backfillAndCalibrateAllSeededRecipes(db: AppDatabase) {
        val foodDao = db.foodDao()
        val categoriesById = foodDao.getAllCategoriesSync().associateBy { it.id }
        val allFoods = foodDao.getAllFoodItemsSync()
        val seededCodes = seedFoods.map { it.itemCode }.toSet()

        // 1. Insert missing default recipes for any food with 0 ingredients (matches by food name)
        val existingRecipesByFoodId = foodDao.getAllRecipeIngredientsSync().groupBy { it.foodItemId }
        val ingredientIdByName = mutableMapOf<String, Long>()

        suspend fun resolveIngredientId(r: SeedRecipeItem): Long {
            return ingredientIdByName.getOrPut(r.ingredientName) {
                val existing = foodDao.findIngredientByName(r.ingredientName)
                if (existing != null) {
                    if (existing.category != r.category) {
                        foodDao.updateIngredient(existing.copy(category = r.category))
                    }
                    existing.id
                } else {
                    foodDao.insertIngredient(
                        IngredientEntity(
                            name = r.ingredientName,
                            category = r.category,
                            defaultUnit = r.unit
                        )
                    )
                }
            }
        }

        val foodIdsByNameAndCat = mutableMapOf<Pair<String, String>, Long>()
        for (food in allFoods) {
            val catType = categoriesById[food.categoryId]?.categoryType ?: continue
            foodIdsByNameAndCat[food.name to catType] = food.id

            // 2. If a seeded item still has an untouched legacy uncalibrated recipe, upgrade it safely
            if (food.itemCode in seededCodes) {
                val existing = existingRecipesByFoodId[food.id].orEmpty()
                val legacyExpected = legacyDefaultRecipes[food.name]
                val calibrated = defaultRecipes[food.name]
                if (existing.isNotEmpty() && legacyExpected != null && calibrated != null && matchesRecipeSignature(existing, legacyExpected)) {
                    foodDao.deleteIngredientsForFood(food.id)
                    for (r in calibrated) {
                        val ingId = resolveIngredientId(r)
                        foodDao.insertFoodItemIngredient(
                            FoodItemIngredientEntity(
                                foodItemId = food.id,
                                ingredientId = ingId,
                                quantity = r.quantity,
                                unit = r.unit
                            )
                        )
                    }
                }
            }
        }

        insertDefaultRecipes(db, foodIdsByNameAndCat)
    }

    private fun matchesRecipeSignature(
        existing: List<com.example.meal.data.model.FoodRecipeIngredient>,
        expected: List<SeedRecipeItem>
    ): Boolean {
        if (existing.size != expected.size) return false
        val actualSet = existing.map { Triple(it.ingredientName.trim(), it.quantity, it.unit.trim()) }.toSet()
        val expectedSet = expected.map { Triple(it.ingredientName.trim(), it.quantity, it.unit.trim()) }.toSet()
        return actualSet == expectedSet
    }

    private suspend fun insertDefaultRecipes(
        db: AppDatabase,
        foodIdsByNameAndCat: Map<Pair<String, String>, Long>
    ) {
        val foodDao = db.foodDao()
        val existingRecipes = foodDao.getAllRecipeIngredientsSync()
        val foodsWithRecipes = existingRecipes.map { it.foodItemId }.toSet()
        val ingredientIdByName = mutableMapOf<String, Long>()

        for ((key, foodId) in foodIdsByNameAndCat) {
            if (foodId in foodsWithRecipes) continue
            val recipeItems = defaultRecipes[key.first] ?: continue
            for (r in recipeItems) {
                val ingId = ingredientIdByName.getOrPut(r.ingredientName) {
                    val existing = foodDao.findIngredientByName(r.ingredientName)
                    if (existing != null) {
                        if (existing.category != r.category) {
                            foodDao.updateIngredient(existing.copy(category = r.category))
                        }
                        existing.id
                    } else {
                        foodDao.insertIngredient(
                            IngredientEntity(
                                name = r.ingredientName,
                                category = r.category,
                                defaultUnit = r.unit
                            )
                        )
                    }
                }
                foodDao.insertFoodItemIngredient(
                    FoodItemIngredientEntity(
                        foodItemId = foodId,
                        ingredientId = ingId,
                        quantity = r.quantity,
                        unit = r.unit
                    )
                )
            }
        }
    }

    private suspend fun upgradeIngredientsCategoriesIfNeeded(db: AppDatabase) {
        val foodDao = db.foodDao()
        val allIngredients = foodDao.getAllIngredientsSync()
        for (ing in allIngredients) {
            if (ing.category == "ডিম ও সবজি") {
                val newCategory = if (ing.name.trim() == "ডিম") "ডিম" else "শাকসবজি"
                foodDao.updateIngredient(ing.copy(category = newCategory))
            }
        }
    }
}
