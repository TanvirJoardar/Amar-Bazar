package com.example.meal.domain

import com.example.meal.data.model.CategoryType
import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodType
import com.example.meal.data.model.MealSlot
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MealPlanValidatorTest {

    private val catBreakfast = FoodCategoryEntity(1, "নাস্তা", categoryType = CategoryType.BREAKFAST_SHORT, mealSlot = MealSlot.BREAKFAST)
    private val catVeg = FoodCategoryEntity(2, "সবজি", categoryType = CategoryType.LUNCH_VEGETABLE, mealSlot = MealSlot.LUNCH)
    private val catCurry = FoodCategoryEntity(3, "তরকারি", categoryType = CategoryType.LUNCH_CURRY, mealSlot = MealSlot.LUNCH)
    private val catProtein = FoodCategoryEntity(4, "প্রোটিন", categoryType = CategoryType.LUNCH_PROTEIN, mealSlot = MealSlot.LUNCH)
    private val catBhorta = FoodCategoryEntity(5, "ভর্তা ও ডাল", categoryType = CategoryType.LUNCH_SHORT, mealSlot = MealSlot.LUNCH)
    private val catExtra = FoodCategoryEntity(6, "সালাদ ও অতিরিক্ত", categoryType = CategoryType.LUNCH_EXTRA, mealSlot = MealSlot.LUNCH)
    private val categories = listOf(catBreakfast, catVeg, catCurry, catProtein, catBhorta, catExtra)

    private val bVegBhaji = FoodItemEntity(10, "সবজি ভাজি", 1, FoodType.BREAKFAST_SHORT, isVegetarian = true)
    private val bEggFry = FoodItemEntity(11, "ডিম পোচ", 1, FoodType.BREAKFAST_NORMAL, isVegetarian = false, containsEgg = true)
    private val bPorota = FoodItemEntity(12, "আলু পরোটা", 1, FoodType.BREAKFAST_SPECIAL, isVegetarian = true)
    private val bDisabled = FoodItemEntity(13, "নিষ্ক্রিয় নাস্তা", 1, FoodType.BREAKFAST_LAZY, isVegetarian = true, isActive = false)
    private val bDherosh = FoodItemEntity(14, "ঢেঁড়স ভাজি", 1, FoodType.BREAKFAST_NORMAL, isVegetarian = true)

    private val vShak = FoodItemEntity(20, "লাল শাক ভাজি", 2, FoodType.VEGETABLE_FRY, isVegetarian = true)
    private val vAloo = FoodItemEntity(21, "আলু ভাজি", 2, FoodType.VEGETABLE_FRY, isVegetarian = true)
    private val vKorola = FoodItemEntity(22, "করলা ভাজি", 2, FoodType.VEGETABLE_FRY, isVegetarian = true)
    private val vShimVeg = FoodItemEntity(23, "শিম", 2, FoodType.VEGETABLE_FRY, isVegetarian = true)
    private val vPatalBhaji = FoodItemEntity(24, "পটল ভাজি", 2, FoodType.VEGETABLE_FRY, isVegetarian = true)
    private val vBhendi = FoodItemEntity(25, "ভেন্ডি", 2, FoodType.VEGETABLE_FRY, isVegetarian = true)

    private val cShimCurry = FoodItemEntity(30, "শিম", 3, FoodType.CURRY, isVegetarian = true)
    private val cChana = FoodItemEntity(31, "ছানা", 3, FoodType.CURRY, isVegetarian = true)
    private val cAlooSoyabin = FoodItemEntity(32, "আলু সয়াবিন", 3, FoodType.CURRY, isVegetarian = true)
    private val cDal = FoodItemEntity(33, "ডাল রান্না", 5, FoodType.DAL, isVegetarian = true, isDal = true)
    private val cNiramish = FoodItemEntity(34, "মিশ্র নিরামিষ", 3, FoodType.CURRY, isVegetarian = true)
    private val cPatal = FoodItemEntity(35, "পটল", 3, FoodType.CURRY, isVegetarian = true)
    private val cKumra = FoodItemEntity(36, "মিষ্টি কুমড়া", 3, FoodType.CURRY, isVegetarian = true)

    private val pFish = FoodItemEntity(40, "রুই মাছ", 4, FoodType.FISH, isVegetarian = false, containsFish = true)
    private val pMeat = FoodItemEntity(41, "গরুর মাংস", 4, FoodType.MEAT, isVegetarian = false, containsMeat = true)
    private val pEgg = FoodItemEntity(42, "ডিম কারি", 4, FoodType.EGG, isVegetarian = false, containsEgg = true)
    private val pSkinFry = FoodItemEntity(43, "চামড়া ভাজি", 2, FoodType.VEGETABLE_FRY, isVegetarian = false, containsMeat = true, isSkinFry = true)

    private val bhortaAloo = FoodItemEntity(50, "আলু ভর্তা", 5, FoodType.BHORTA, isVegetarian = true, isBhorta = true)
    private val bhortaBegun = FoodItemEntity(51, "বেগুন ভর্তা", 5, FoodType.BHORTA, isVegetarian = true, isBhorta = true)
    private val bhortaDal = FoodItemEntity(52, "ডাল ভর্তা", 5, FoodType.BHORTA, isVegetarian = true, isBhorta = true, isDal = true)
    private val bhortaFish = FoodItemEntity(53, "মাছ ভর্তা", 5, FoodType.BHORTA, isVegetarian = false, containsFish = true, isBhorta = true)

    private val sCucumber = FoodItemEntity(60, "শসা", 6, FoodType.SALAD, isVegetarian = true)

    private val allFoods = listOf(
        bVegBhaji, bEggFry, bPorota, bDisabled, bDherosh,
        vShak, vAloo, vKorola, vShimVeg, vPatalBhaji, vBhendi,
        cShimCurry, cChana, cAlooSoyabin, cDal, cNiramish, cPatal, cKumra,
        pFish, pMeat, pEgg, pSkinFry,
        bhortaAloo, bhortaBegun, bhortaDal, bhortaFish,
        sCucumber
    )

    private fun buildValidFeb2025Days(): MutableList<ParsedDayPlan> {
        val dates = MealCalendarHelper.allDatesInMonth(2, 2025) // 28 days
        val bPool = listOf(bVegBhaji.id, bPorota.id)
        val vPool = listOf(vShak.id, vAloo.id, vKorola.id)
        val cPool = listOf(cChana.id, cAlooSoyabin.id, cNiramish.id)
        val pFish2 = FoodItemEntity(44, "তেলাপিয়া মাছ", 4, FoodType.FISH, isVegetarian = false, containsFish = true)
        val pMeat2 = FoodItemEntity(45, "মুরগি", 4, FoodType.MEAT, isVegetarian = false, containsMeat = true)
        val pEgg2 = FoodItemEntity(46, "ডিম ভুনা", 4, FoodType.EGG, isVegetarian = false, containsEgg = true)
        // Rotate 6 distinct curry+protein combos (Fish1 -> Meat1 -> Egg1 -> Fish2 -> Meat2 -> Egg2)
        val curryCombos = listOf(
            listOf(cPool[0], pFish.id),
            listOf(pMeat.id),
            listOf(cPool[1], pEgg.id),
            listOf(cPool[2], pFish2.id),
            listOf(pMeat2.id),
            listOf(cPatal.id, pEgg2.id)
        )

        return dates.mapIndexed { idx, date ->
            val bId = bPool[idx % bPool.size]
            val vId = vPool[idx % vPool.size]
            val cIds = curryCombos[idx % curryCombos.size]
            ParsedDayPlan(
                date = date,
                dayName = MealCalendarHelper.bengaliDayName(date),
                weekNumber = MealCalendarHelper.weekNumberForDay(idx + 1),
                mealType = "normal",
                breakfastBaseItem = "",
                breakfastItemIds = listOf(bId),
                lunchBaseItem = "",
                lunchVegetableIds = listOf(vId),
                lunchCurryIds = cIds,
                lunchBhortaIds = emptyList(),
                lunchDalIncluded = idx % 2 == 0,
                lunchSaladIds = emptyList(),
                lunchExtraIds = emptyList(),
                dinnerBaseItem = "",
                dinnerItemIds = emptyList()
            )
        }.toMutableList()
    }

    private val extraFoodsForRotation = listOf(
        FoodItemEntity(44, "তেলাপিয়া মাছ", 4, FoodType.FISH, isVegetarian = false, containsFish = true),
        FoodItemEntity(45, "মুরগি", 4, FoodType.MEAT, isVegetarian = false, containsMeat = true),
        FoodItemEntity(46, "ডিম ভুনা", 4, FoodType.EGG, isVegetarian = false, containsEgg = true)
    )
    private val testFoods = allFoods + extraFoodsForRotation

    @Test
    fun `valid full month plan with normal and bhorta days passes validation`() {
        val days = buildValidFeb2025Days()
        // Add a valid Bhorta Day on day 5 (idx = 4; neighbors idx=3 and idx=5 have dalIncluded=false)
        days[4] = days[4].copy(
            mealType = "bhorta_day",
            lunchVegetableIds = emptyList(),
            lunchCurryIds = emptyList(),
            lunchBhortaIds = listOf(bhortaAloo.id, bhortaDal.id),
            lunchDalIncluded = true,
            dinnerBaseItem = "",
            dinnerItemIds = listOf(cKumra.id)
        )
        val res = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertTrue("Expected valid plan, errors: ${res.allErrorsForUi()}", res.isValid)
    }

    @Test
    fun `maach bhorta is allowed on bhorta day and prevents fish on adjacent day`() {
        val days = buildValidFeb2025Days()
        // idx=4: make idx=3 a meat day, idx=4 Bhorta Day with মাছ ভর্তা, idx=5 an egg day -> VALID
        days[3] = days[3].copy(lunchCurryIds = listOf(pMeat.id))
        days[4] = days[4].copy(
            mealType = "bhorta_day",
            lunchVegetableIds = emptyList(),
            lunchCurryIds = emptyList(),
            lunchBhortaIds = listOf(bhortaAloo.id, bhortaFish.id),
            lunchDalIncluded = true,
            dinnerBaseItem = "",
            dinnerItemIds = listOf(cKumra.id)
        )
        days[5] = days[5].copy(lunchCurryIds = listOf(cPatal.id, pEgg.id))
        val validRes = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertTrue("Expected valid মাছ ভর্তা day, errors: ${validRes.allErrorsForUi()}", validRes.isValid)

        // Put fish on day 6 (idx=5) -> consecutive fish with মাছ ভর্তা must fail!
        days[5] = days[5].copy(lunchCurryIds = listOf(pFish.id))
        val conflictRes = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertFalse(conflictRes.isValid)
        assertTrue(conflictRes.dayErrors["2025-02-06"].orEmpty().any { "মাছ" in it })
    }

    @Test
    fun `normal day plain veg curry without fish or egg or meat is rejected`() {
        val days = buildValidFeb2025Days()
        days[0] = days[0].copy(lunchCurryIds = listOf(cChana.id))
        val res = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertFalse(res.isValid)
        assertTrue(res.dayErrors["2025-02-01"].orEmpty().any { "মাছ বা ডিম" in it })
    }

    @Test
    fun `normal day with dinner item is rejected`() {
        val days = buildValidFeb2025Days()
        days[0] = days[0].copy(dinnerBaseItem = "ভাত", dinnerItemIds = listOf(cPatal.id))
        val res = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertFalse(res.isValid)
        assertTrue(res.dayErrors["2025-02-01"].orEmpty().any { "সাধারণ দিনে রাতের খাবার" in it })
    }

    @Test
    fun `normal fish day egg day and meat day pass without requiring extra protein`() {
        val days = buildValidFeb2025Days()
        days[0] = days[0].copy(lunchCurryIds = listOf(cChana.id, pFish.id))
        days[1] = days[1].copy(lunchCurryIds = listOf(pMeat.id))
        days[2] = days[2].copy(lunchCurryIds = listOf(cAlooSoyabin.id, pEgg.id))
        val res = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertTrue("Expected valid fish/meat/egg days, errors: ${res.allErrorsForUi()}", res.isValid)
    }

    @Test
    fun `breakfast rules reject wrong count or lunch category item`() {
        val days = buildValidFeb2025Days()
        days[0] = days[0].copy(breakfastItemIds = listOf(bVegBhaji.id, bPorota.id))
        days[2] = days[2].copy(breakfastItemIds = listOf(vShak.id))
        val res = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertFalse(res.isValid)
        assertTrue(res.dayErrors["2025-02-01"].orEmpty().any { "ঠিক ১টি" in it })
        assertTrue(res.dayErrors["2025-02-03"].orEmpty().any { "দুপুরের ক্যাটেগরির" in it })
    }

    @Test
    fun `consecutive fish meat egg and dal days rejected`() {
        val days = buildValidFeb2025Days()
        days[0] = days[0].copy(lunchCurryIds = listOf(pFish.id))
        days[1] = days[1].copy(lunchCurryIds = listOf(pFish.id))
        days[4] = days[4].copy(lunchCurryIds = listOf(pMeat.id))
        days[5] = days[5].copy(lunchCurryIds = listOf(pMeat.id))
        days[8] = days[8].copy(breakfastItemIds = listOf(bEggFry.id))
        days[9] = days[9].copy(lunchCurryIds = listOf(pEgg.id))
        days[12] = days[12].copy(lunchDalIncluded = true)
        days[13] = days[13].copy(lunchDalIncluded = true)

        val res = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertFalse(res.isValid)
        assertTrue(res.dayErrors["2025-02-02"].orEmpty().any { "মাছ" in it })
        assertTrue(res.dayErrors["2025-02-06"].orEmpty().any { "মাংস" in it })
        assertTrue(res.dayErrors["2025-02-10"].orEmpty().any { "ডিম" in it })
        assertTrue(res.dayErrors["2025-02-14"].orEmpty().any { "ডাল" in it })
    }

    @Test
    fun `special bhorta day enforces dal without dal bhorta shortcut and exactly one veg dinner`() {
        val days = buildValidFeb2025Days()

        // Missing separate dal even when ডাল ভর্তা is present, AND 2 dinner items -> must fail
        days[4] = days[4].copy(
            mealType = "bhorta_day",
            lunchVegetableIds = emptyList(),
            lunchCurryIds = emptyList(),
            lunchBhortaIds = listOf(bhortaAloo.id, bhortaDal.id),
            lunchDalIncluded = false,
            dinnerBaseItem = "ভাত",
            dinnerItemIds = listOf(cKumra.id, cPatal.id)
        )
        val invalid1 = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertFalse(invalid1.isValid)
        assertTrue(invalid1.dayErrors["2025-02-05"].orEmpty().any { "ডাল" in it })
        assertTrue(invalid1.dayErrors["2025-02-05"].orEmpty().any { "ঠিক ১টি নিরামিষ তরকারি" in it })

        // Non-veg dinner (fish) or missing dinner on Bhorta Day -> must fail
        days[4] = days[4].copy(lunchDalIncluded = true, dinnerItemIds = listOf(pFish.id))
        val invalid2 = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertFalse(invalid2.isValid)
        assertTrue(invalid2.dayErrors["2025-02-05"].orEmpty().any { "নিরামিষ তরকারি" in it })

        // Consecutive bhorta day -> must fail
        days[4] = days[4].copy(dinnerItemIds = listOf(cKumra.id))
        days[5] = days[5].copy(
            mealType = "bhorta_day",
            lunchVegetableIds = emptyList(),
            lunchCurryIds = emptyList(),
            lunchBhortaIds = listOf(bhortaAloo.id, bhortaBegun.id),
            lunchDalIncluded = true,
            dinnerBaseItem = "ভাত",
            dinnerItemIds = listOf(cPatal.id)
        )
        val consecutiveBhorta = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertFalse(consecutiveBhorta.isValid)
        assertTrue(consecutiveBhorta.dayErrors["2025-02-06"].orEmpty().any { "ভর্তা" in it })
    }

    @Test
    fun `meat and skin fry same day rejected`() {
        val days = buildValidFeb2025Days()
        days[10] = days[10].copy(
            lunchVegetableIds = listOf(pSkinFry.id),
            lunchCurryIds = listOf(pMeat.id)
        )
        val res = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertFalse(res.isValid)
        assertTrue(res.dayErrors["2025-02-11"].orEmpty().any { "চামড়া ভাজি" in it })
    }

    @Test
    fun `same day and previous day duplicate and equivalent preparation rejected`() {
        val days = buildValidFeb2025Days()
        // Same day lunch veg পটল ভাজি vs lunch curry পটল
        days[2] = days[2].copy(
            lunchVegetableIds = listOf(vPatalBhaji.id),
            lunchCurryIds = listOf(cPatal.id, pEgg.id)
        )
        // Previous day breakfast ঢেঁড়স ভাজি (day 8) -> next day lunch ভেন্ডি (day 9)
        days[7] = days[7].copy(breakfastItemIds = listOf(bDherosh.id))
        days[8] = days[8].copy(lunchVegetableIds = listOf(vBhendi.id))
        // Previous day শিম (day 14) -> next day শিম (day 15) and salad শসা repeated (day 18->19)
        days[14] = days[14].copy(lunchVegetableIds = listOf(vShimVeg.id))
        days[15] = days[15].copy(lunchCurryIds = listOf(cShimCurry.id, pFish.id))
        days[18] = days[18].copy(lunchSaladIds = listOf(sCucumber.id))
        days[19] = days[19].copy(lunchSaladIds = listOf(sCucumber.id))

        val res = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertFalse(res.isValid)
        assertTrue(res.dayErrors["2025-02-03"].orEmpty().any { "সমতুল্য" in it || "পটল" in it })
        assertTrue(res.dayErrors["2025-02-09"].orEmpty().any { "সমতুল্য" in it || "ভেন্ডি" in it })
        assertTrue(res.dayErrors["2025-02-16"].orEmpty().any { "শিম" in it })
        assertTrue(res.dayErrors["2025-02-20"].orEmpty().any { "শসা" in it })
    }

    @Test
    fun `weekly boundary day 7 to day 8 violation rejected`() {
        val days = buildValidFeb2025Days()
        days[6] = days[6].copy(lunchCurryIds = listOf(pFish.id)) // Day 7 (End of Week 1)
        days[7] = days[7].copy(lunchCurryIds = listOf(pFish.id)) // Day 8 (Start of Week 2)
        val res = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertFalse(res.isValid)
        assertTrue(res.dayErrors["2025-02-08"].orEmpty().isNotEmpty())
    }

    @Test
    fun `previous month last day boundary violation rejected`() {
        val days = buildValidFeb2025Days()
        val prevLastDay = days[0].copy(
            date = "2025-01-31",
            lunchCurryIds = listOf(pMeat.id),
            lunchDalIncluded = false
        )
        days[0] = days[0].copy(lunchCurryIds = listOf(pMeat.id))
        val res = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories, previousMonthLastDay = prevLastDay)
        assertFalse(res.isValid)
        assertTrue(res.dayErrors["2025-02-01"].orEmpty().any { "মাংস" in it })
    }

    @Test
    fun `disabled or missing food id and missing dates rejected`() {
        val days = buildValidFeb2025Days()
        days[0] = days[0].copy(breakfastItemIds = listOf(bDisabled.id))
        days[1] = days[1].copy(breakfastItemIds = listOf(99999L))
        days.removeAt(days.lastIndex) // missing 2025-02-28

        val res = MealPlanValidator.validatePlan(2, 2025, days, testFoods, categories)
        assertFalse(res.isValid)
        assertTrue(res.missingDates.contains("2025-02-28"))
        assertTrue(res.dayErrors["2025-02-01"].orEmpty().any { "নিষ্ক্রিয়" in it })
        assertTrue(res.dayErrors["2025-02-02"].orEmpty().any { "অজানা" in it })
    }
}
