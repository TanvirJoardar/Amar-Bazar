package com.example.meal.domain

import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodType
import com.example.meal.data.model.MealSlot

data class MealValidationResult(
    val isValid: Boolean,
    val missingDates: List<String> = emptyList(),
    val dayErrors: Map<String, List<String>> = emptyMap(),
    val summaryErrors: List<String> = emptyList()
) {
    fun allErrorsForUi(): List<String> {
        val list = mutableListOf<String>()
        if (missingDates.isNotEmpty()) {
            list.add("অনুপস্থিত তারিখ (${missingDates.size}টি): ${missingDates.joinToString(", ")}")
        }
        dayErrors.toSortedMap().forEach { (date, errs) ->
            errs.forEach { err -> list.add("$date: $err") }
        }
        list.addAll(summaryErrors)
        return list.distinct()
    }
}

object MealPlanValidator {

    fun validatePlan(
        month: Int,
        year: Int,
        days: List<ParsedDayPlan>,
        allFoods: List<FoodItemEntity>,
        allCategories: List<FoodCategoryEntity>,
        previousMonthLastDay: ParsedDayPlan? = null,
        curryFishMapping: Map<Long, Set<Long>>? = null
    ): MealValidationResult {
        val foodMap = allFoods.associateBy { it.id }
        val categoryMap = allCategories.associateBy { it.id }
        val expectedDates = MealCalendarHelper.allDatesInMonth(month, year)
        val dayErrors = mutableMapOf<String, MutableList<String>>()
        val summaryErrors = mutableListOf<String>()

        fun addDayError(date: String, msg: String) {
            dayErrors.getOrPut(date) { mutableListOf() }.add(msg)
        }

        // Check duplicate dates
        val seenDates = mutableSetOf<String>()
        val dayByDate = mutableMapOf<String, ParsedDayPlan>()
        for (day in days) {
            if (!seenDates.add(day.date)) {
                addDayError(day.date, "একই তারিখের (${day.date}) একাধিক এন্ট্রি পাওয়া গেছে।")
            } else {
                dayByDate[day.date] = day
            }
        }

        // Check missing dates & extra invalid dates
        val missingDates = expectedDates.filter { it !in dayByDate }
        if (missingDates.isNotEmpty()) {
            summaryErrors.add("মাসের সব তারিখ (${expectedDates.size} দিন) সম্পূর্ণ হয়নি; ${missingDates.size}টি দিন বাকি আছে।")
        }
        val extraDates = dayByDate.keys.filter { it !in expectedDates.toSet() }
        extraDates.forEach { d ->
            addDayError(d, "নির্বাচিত মাসের বাইরের তারিখ ($d) রয়েছে।")
        }

        val orderedDays = expectedDates.mapNotNull { dayByDate[it] }

        // Per-day validation + boundary comparison with previous day (including weekly & previousMonthLastDay)
        orderedDays.forEachIndexed { index, day ->
            val prevDay: ParsedDayPlan? = if (index == 0) previousMonthLastDay else orderedDays[index - 1]
            validateSingleDay(
                day = day,
                prevDay = prevDay,
                foodMap = foodMap,
                categoryMap = categoryMap,
                curryFishMapping = curryFishMapping,
                addError = { msg -> addDayError(day.date, msg) }
            )
        }

        val isValid = missingDates.isEmpty() && dayErrors.isEmpty() && summaryErrors.isEmpty()
        return MealValidationResult(
            isValid = isValid,
            missingDates = missingDates,
            dayErrors = dayErrors.mapValues { it.value.distinct() },
            summaryErrors = summaryErrors.distinct()
        )
    }

    private fun validateSingleDay(
        day: ParsedDayPlan,
        prevDay: ParsedDayPlan?,
        foodMap: Map<Long, FoodItemEntity>,
        categoryMap: Map<Long, FoodCategoryEntity>,
        curryFishMapping: Map<Long, Set<Long>>? = null,
        addError: (String) -> Unit
    ) {
        val breakfastFoods = resolveIds(day.breakfastItemIds, foodMap, "সকালের খাবার", addError)
        val lunchVegFoods = resolveIds(day.lunchVegetableIds, foodMap, "দুপুরের সবজি/ভাজি", addError)
        val lunchCurryFoods = resolveIds(day.lunchCurryIds, foodMap, "দুপুরের তরকারি", addError)
        val lunchBhortaFoods = resolveIds(day.lunchBhortaIds, foodMap, "দুপুরের ভর্তা", addError)
        val lunchSaladFoods = resolveIds(day.lunchSaladIds, foodMap, "দুপুরের সালাদ", addError)
        val lunchExtraFoods = resolveIds(day.lunchExtraIds, foodMap, "দুপুরের অতিরিক্ত আইটেম", addError)
        val dinnerFoods = resolveIds(day.dinnerItemIds, foodMap, "রাতের খাবার", addError)

        val allLunchIds = day.lunchVegetableIds + day.lunchCurryIds + day.lunchBhortaIds + day.lunchSaladIds + day.lunchExtraIds
        val allLunchFoods = lunchVegFoods + lunchCurryFoods + lunchBhortaFoods + lunchSaladFoods + lunchExtraFoods
        val allTodayIds = day.breakfastItemIds + allLunchIds + day.dinnerItemIds
        val allTodayFoods = breakfastFoods + allLunchFoods + dinnerFoods

        // 1. Breakfast rules: exactly 1 accompaniment item from Breakfast category
        if (day.breakfastItemIds.size != 1) {
            addError("সকালের খাবারে ঠিক ১টি খাবার আইটেম থাকতে হবে (বর্তমান: ${day.breakfastItemIds.size}টি)।")
        } else {
            val bFood = foodMap[day.breakfastItemIds.first()]
            val bCat = bFood?.let { categoryMap[it.categoryId] }
            if (bCat != null && bCat.mealSlot == MealSlot.LUNCH) {
                addError("সকালের খাবারে দুপুরের ক্যাটেগরির আইটেম ('${bFood.name}') দেওয়া হয়েছে।")
            }
            if (bFood != null && (bFood.isBhorta || bFood.containsFish || bFood.containsMeat)) {
                addError("সকালের খাবারে ভর্তা, মাছ বা মাংস ('${bFood.name}') রাখা যাবে না।")
            }
        }

        // 3 & 4. Lunch & Dinner structure (Normal Day vs Special Bhorta Day)
        val isBhortaDay = day.mealType == "bhorta_day" || lunchBhortaFoods.any { it.isBhorta }
        if (isBhortaDay) {
            val distinctBhortaIds = day.lunchBhortaIds.distinct()
            if (distinctBhortaIds.size < 2) {
                addError("ভর্তা দিবসে (Bhorta Day) কমপক্ষে ২টি ভিন্ন ভর্তা আইটেম থাকতে হবে।")
            }
            if (day.lunchBhortaIds.size != distinctBhortaIds.size) {
                addError("ভর্তা দিবসে একই ভর্তা আইটেম একাধিকবার যোগ করা হয়েছে।")
            }
            if (lunchBhortaFoods.any { !it.isBhorta }) {
                addError("ভর্তা তালিকায় অ-ভর্তা আইটেম যোগ করা হয়েছে।")
            }
            val hasDedicatedDal = day.lunchDalIncluded ||
                allLunchFoods.any { it.foodType == FoodType.DAL || (it.isDal && !it.isBhorta) }
            if (!hasDedicatedDal) {
                addError("ভর্তা দিবসে দুপুরের খাবারে 'ডাল' অন্তর্ভুক্ত থাকা আবশ্যক।")
            }
            if (day.lunchVegetableIds.isNotEmpty() || day.lunchCurryIds.isNotEmpty()) {
                addError("ভর্তা দিবসে সাধারণ দুপুরের সবজি/ভাজি বা তরকারি আইটেম যোগ করা যাবে না।")
            }
            if (allLunchFoods.any { (!it.isBhorta && it.containsFish) || it.containsMeat }) {
                addError("ভর্তা দিবসে দুপুরের খাবারে আলাদা মাছের তরকারি বা মাংস রাখা যাবে না।")
            }

            // Dinner on Bhorta Day: MUST contain EXACTLY ONE vegetarian curry (no fish/meat/egg)
            if (day.dinnerItemIds.size != 1) {
                addError("ভর্তা দিবসে রাতের খাবারে ঠিক ১টি নিরামিষ তরকারি থাকতে হবে (বর্তমান: ${day.dinnerItemIds.size}টি)।")
            }
            if (dinnerFoods.any { !it.isVegetarian || it.containsFish || it.containsMeat || it.containsEgg || it.isSkinFry }) {
                addError("ভর্তা দিবসে রাতের খাবারে অবশ্যই নিরামিষ তরকারি থাকতে হবে (মাছ, মাংস বা ডিম নয়)।")
            }
            if (dinnerFoods.any { it.isBhorta }) {
                addError("ভর্তা দিবসে রাতের খাবারে ভর্তা নয়, ১টি নিরামিষ তরকারি রাখতে হবে।")
            }
            if (day.lunchDalIncluded && dinnerFoods.any { it.foodType == FoodType.DAL }) {
                addError("ভর্তা দিবসে দুপুরে ডাল থাকায় রাতের খাবারে আলাদা নিরামিষ সবজি/তরকারি নির্বাচন করুন।")
            }
        } else {
            // Normal day Lunch: Rice + 1 Veg/Fry + 1 Curry (must include Fish or Egg, or Meat/Animal item)
            if (day.lunchVegetableIds.size != 1) {
                addError("সাধারণ দিনের দুপুরে ঠিক ১টি সবজি/ভাজি আইটেম থাকতে হবে।")
            }
            if (day.lunchCurryIds.isEmpty()) {
                addError("সাধারণ দিনের দুপুরে ১টি তরকারি (মাছ/ডিমসহ বা মাংস/প্রাণিজ আইটেম) থাকতে হবে।")
            }
            if (day.lunchCurryIds.size != day.lunchCurryIds.distinct().size) {
                addError("দুপুরের তরকারিতে একই আইটেম একাধিকবার যোগ করা হয়েছে।")
            }
            if (day.lunchBhortaIds.isNotEmpty()) {
                addError("ভর্তা আইটেম ব্যবহার করলে দিনটিকে ভর্তা দিবস (bhorta_day) হিসেবে ২টি ভর্তা ও ডালসহ নির্ধারণ করুন।")
            }
            if (lunchVegFoods.any { it.containsFish || it.containsMeat || it.isBhorta }) {
                addError("সবজি/ভাজি স্লটে মাছ, মাংস বা ভর্তা দেওয়া যাবে না।")
            }
            if (lunchCurryFoods.any { it.isBhorta }) {
                addError("সাধারণ দিনের তরকারি স্লটে ভর্তা দেওয়া যাবে না।")
            }
            if (lunchCurryFoods.isNotEmpty()) {
                val standaloneFish = lunchCurryFoods.filter { it.foodType == FoodType.FISH }
                val standaloneMeat = lunchCurryFoods.filter { it.foodType == FoodType.MEAT }
                val standaloneEgg = lunchCurryFoods.filter { it.foodType == FoodType.EGG }
                val curryDishes = lunchCurryFoods.filter { it.foodType == FoodType.CURRY }

                val proteinTypeCount = listOf(
                    standaloneFish.isNotEmpty(),
                    standaloneMeat.isNotEmpty(),
                    standaloneEgg.isNotEmpty()
                ).count { it }

                if (proteinTypeCount > 1) {
                    addError("একই দিনের দুপুরের তরকারিতে মাছ, মাংস ও ডিম একসাথে রাখা যাবে না।")
                } else if (standaloneFish.size > 1 || standaloneMeat.size > 1 || standaloneEgg.size > 1 || curryDishes.size > 1) {
                    addError("দুপুরের তরকারিতে একাধিক মাছ, মাংস, ডিম বা সবজি তরকারি রাখা যাবে না।")
                } else if (standaloneMeat.size == 1 && curryDishes.isEmpty()) {
                    // Valid MEAT combo
                } else if (standaloneMeat.size == 1 && curryDishes.isNotEmpty()) {
                    addError("মাংসের দিনে আলাদা তরকারি বা মাছ/ডিমের দরকার নেই।")
                } else if (standaloneFish.size == 1 && curryDishes.size == 1) {
                    val fish = standaloneFish.first()
                    val curry = curryDishes.first()
                    val allowedFish = curryFishMapping?.get(curry.id)
                    if (allowedFish != null && fish.id !in allowedFish) {
                        addError("'${curry.name}'-এর সাথে '${fish.name}' তরকারি ↔ মাছ ম্যাপিংয়ে অনুমোদিত নয়।")
                    }
                } else if (standaloneEgg.size == 1 && curryDishes.size == 1) {
                    val curry = curryDishes.first()
                    if (!curry.isVegetarian || curry.containsEgg || curry.containsFish) {
                        addError("ডিমের সাথে শুধুমাত্র নিরামিষ তরকারি রাখা যাবে ('${curry.name}' নয়)।")
                    }
                } else if (standaloneFish.size == 1 && curryDishes.isEmpty()) {
                    addError("মাছের সাথে ১টি তরকারি আইটেম থাকতে হবে।")
                } else if (standaloneEgg.size == 1 && curryDishes.isEmpty()) {
                    addError("ডিমের সাথে ১টি নিরামিষ তরকারি থাকতে হবে।")
                } else if (lunchCurryFoods.none { it.containsFish || it.containsMeat || it.containsEgg }) {
                    addError("সাধারণ দিনের দুপুরের তরকারির সাথে অবশ্যই একটি মাছ বা ডিম থাকতে হবে (অথবা মাংস/প্রাণিজ আইটেম থাকতে হবে)।")
                }
            }

            // Normal day Dinner: NO dinner item generated
            if (day.dinnerItemIds.isNotEmpty()) {
                addError("সাধারণ দিনে রাতের খাবার রাখা যাবে না (শুধুমাত্র ভর্তা দিবসে ১টি নিরামিষ তরকারি হবে)।")
            }
        }

        // 5. Meat Day & চামড়া ভাজি restriction across all meals
        val hasRealMeat = allTodayFoods.any { it.containsMeat && !it.isSkinFry }
        val hasSkinFry = allTodayFoods.any { it.isSkinFry }
        if (hasRealMeat && hasSkinFry) {
            addError("যেদিন মাংস রান্না হবে সেদিন কোনো বেলায় 'চামড়া ভাজি' রাখা যাবে না।")
        }

        // 6. Same-day duplication checks (Breakfast vs Lunch, Lunch Veg vs Lunch Curry, & vs Dinner)
        checkSameDayConflict(
            groupA = breakfastFoods,
            groupB = allLunchFoods,
            label = "সকাল ও দুপুরের খাবারে",
            addError = addError
        )
        checkSameDayConflict(
            groupA = lunchVegFoods,
            groupB = lunchCurryFoods,
            label = "দুপুরের সবজি/ভাজি ও তরকারিতে",
            addError = addError
        )
        if (dinnerFoods.isNotEmpty()) {
            checkSameDayConflict(
                groupA = breakfastFoods,
                groupB = dinnerFoods,
                label = "সকাল ও রাতের খাবারে",
                addError = addError
            )
            checkSameDayConflict(
                groupA = allLunchFoods,
                groupB = dinnerFoods,
                label = "দুপুর ও রাতের খাবারে",
                addError = addError
            )
        }
        val extraSaladDuplicates = (lunchSaladFoods + lunchExtraFoods)
            .groupBy { it.id }
            .filterValues { it.size > 1 }
        if (extraSaladDuplicates.isNotEmpty()) {
            val dupNames = extraSaladDuplicates.values.map { it.first().name }.joinToString(", ")
            addError("একই দিনে সালাদ বা অতিরিক্ত আইটেম পুনরাবৃত্তি হয়েছে: $dupNames")
        }

        // 7. Cross-day rules against previous day (also covers weekly & previous-month boundaries)
        if (prevDay != null) {
            val prevAllIds = (prevDay.breakfastItemIds +
                prevDay.lunchVegetableIds +
                prevDay.lunchCurryIds +
                prevDay.lunchBhortaIds +
                prevDay.lunchSaladIds +
                prevDay.lunchExtraIds +
                prevDay.dinnerItemIds)

            val prevFoods = prevAllIds.mapNotNull { foodMap[it] }
            val prevLunchFoods = (prevDay.lunchVegetableIds + prevDay.lunchCurryIds + prevDay.lunchBhortaIds)
                .mapNotNull { foodMap[it] }

            // Consecutive Fish across all meals (BH07 মাছ ভর্তা does not count as fish day)
            if (prevFoods.any { it.containsFish && !it.isBhorta } && allTodayFoods.any { it.containsFish && !it.isBhorta }) {
                addError("পরপর দুই দিন মাছ রাখা যাবে না (গতকালও মাছ ছিল)।")
            }

            // Consecutive Meat (excluding চামড়া ভাজি F08 which is VEG fry forbidden on meat day)
            if (prevFoods.any { it.containsMeat && !it.isSkinFry } && allTodayFoods.any { it.containsMeat && !it.isSkinFry }) {
                addError("পরপর দুই দিন মাংস রাখা যাবে না (গতকালও মাংস ছিল)।")
            }

            // Consecutive Egg across all meals
            if (prevFoods.any { it.containsEgg } && allTodayFoods.any { it.containsEgg }) {
                addError("পরপর দুই দিন ডিম-ভিত্তিক খাবার রাখা যাবে না (গতকালও ডিম ছিল)।")
            }

            // Consecutive Bhorta across all meals
            val prevHadBhorta = prevDay.mealType == "bhorta_day" || prevFoods.any { it.isBhorta }
            val todayHasBhorta = isBhortaDay || allTodayFoods.any { it.isBhorta }
            if (prevHadBhorta && todayHasBhorta) {
                addError("পরপর দুই দিন ভর্তা রাখা যাবে না।")
            }

            // Consecutive Dal across lunch
            val prevHadDalSide = prevDay.lunchDalIncluded ||
                prevLunchFoods.any { it.foodType == FoodType.DAL || (it.isDal && !it.isBhorta) }
            val todayHasDalSide = day.lunchDalIncluded ||
                allLunchFoods.any { it.foodType == FoodType.DAL || (it.isDal && !it.isBhorta) }
            if (prevHadDalSide && todayHasDalSide) {
                addError("আগের দিনের (${prevDay.date}) 'ডাল' আজ পুনরাবৃত্তি হয়েছে; পরপর দুই দিন ডাল রাখা যাবে না।")
            }

            // Previous-Day Item & Equivalent Preparation Duplication across ALL meals
            val prevIdSet = prevAllIds.toSet()
            val duplicateIds = allTodayIds.toSet().intersect(prevIdSet)
            if (duplicateIds.isNotEmpty()) {
                val dupNames = duplicateIds.mapNotNull { foodMap[it]?.name }.joinToString(", ")
                addError("আগের দিনের (${prevDay.date}) খাবার আজ পুনরাবৃত্তি হয়েছে: $dupNames")
            }

            val prevNormalizedNames = prevFoods.map { normalizeName(it.name) }.toSet()
            val sameNameDup = allTodayFoods.filter {
                it.id !in duplicateIds && normalizeName(it.name) in prevNormalizedNames
            }
            if (sameNameDup.isNotEmpty()) {
                addError("আগের দিনের (${prevDay.date}) একই খাবার আজ পুনরাবৃত্তি হয়েছে: ${sameNameDup.joinToString { it.name }}")
            }

            val prevPrepKeys = prevFoods.flatMap { canonicalPreparationKeys(it) }.toSet()
            val equivDup = allTodayFoods.filter { todayFood ->
                todayFood.id !in duplicateIds &&
                    normalizeName(todayFood.name) !in prevNormalizedNames &&
                    canonicalPreparationKeys(todayFood).any { it in prevPrepKeys }
            }
            if (equivDup.isNotEmpty()) {
                addError("আগের দিনের (${prevDay.date}) সমতুল্য প্রস্তুতির খাবার আজ পুনরাবৃত্তি হয়েছে: ${equivDup.joinToString { it.name }}")
            }
        }
    }

    private fun checkSameDayConflict(
        groupA: List<FoodItemEntity>,
        groupB: List<FoodItemEntity>,
        label: String,
        addError: (String) -> Unit
    ) {
        if (groupA.isEmpty() || groupB.isEmpty()) return
        val idsA = groupA.map { it.id }.toSet()
        val exactIdOverlap = groupB.filter { it.id in idsA }
        if (exactIdOverlap.isNotEmpty()) {
            addError("$label একই আইটেম পুনরাবৃত্তি হয়েছে: ${exactIdOverlap.joinToString { it.name }}")
            return
        }
        val namesA = groupA.map { normalizeName(it.name) }.toSet()
        val sameNameOverlap = groupB.filter { normalizeName(it.name) in namesA }
        if (sameNameOverlap.isNotEmpty()) {
            addError("$label একই নামের খাবার (${sameNameOverlap.joinToString { it.name }}) পুনরাবৃত্তি হয়েছে।")
            return
        }
        val prepKeysA = groupA.flatMap { canonicalPreparationKeys(it) }.toSet()
        val equivOverlap = groupB.filter { foodB ->
            canonicalPreparationKeys(foodB).any { it in prepKeysA }
        }
        if (equivOverlap.isNotEmpty()) {
            addError("$label সমতুল্য প্রস্তুতির খাবার (${equivOverlap.joinToString { it.name }}) পুনরাবৃত্তি হয়েছে।")
        }
    }

    private fun resolveIds(
        ids: List<Long>,
        foodMap: Map<Long, FoodItemEntity>,
        sectionLabel: String,
        addError: (String) -> Unit
    ): List<FoodItemEntity> {
        val resolved = mutableListOf<FoodItemEntity>()
        for (id in ids) {
            val food = foodMap[id]
            if (food == null) {
                addError("$sectionLabel-এ অজানা খাবার আইডি ($id) পাওয়া গেছে যা ডাটাবেজে নেই।")
            } else {
                if (!food.isActive) {
                    addError("$sectionLabel-এ নিষ্ক্রিয় খাবার ('${food.name}') নির্বাচন করা হয়েছে।")
                }
                resolved.add(food)
            }
        }
        return resolved
    }

    private fun canonicalPreparationKeys(food: FoodItemEntity): Set<String> {
        val norm = normalizeName(food.name)
        val keys = mutableSetOf("name:$norm")
        val canon = com.example.meal.domain.offline.canonicalDishName(food.name)
        if (canon.isNotEmpty()) {
            keys.add("canon:$canon")
        }

        if (!food.isBhorta) {
            val stripped = norm
                .removeSuffix(" ভাজি")
                .removeSuffix(" রান্না")
                .removeSuffix(" কারি")
                .removeSuffix(" মাছ")
                .trim()
            if (stripped.isNotEmpty()) {
                keys.add("base:$stripped")
            }
            if ("ঢেঁড়স" in norm || "ভেন্ডি" in norm) keys.add("syn:okra")
            if ("টমেটো" in norm) keys.add("syn:tomato")
            if ("পালং শাক" in norm) keys.add("syn:palong_shak")
            if ("ফুলকপি" in norm) keys.add("syn:fulkopi")
            if ("পাতাকপি" in norm) keys.add("syn:patakopi")
            if (norm == "শিম" || norm == "শিম আলু ভাজি") keys.add("syn:shim")
            if (norm == "বরবটি" || norm == "বরবটি আলু ভাজি") keys.add("syn:borboti")
            if (norm == "বেগুন" || norm == "মুলা-বেগুন" || norm == "মুলা/বেগুন") keys.add("syn:begun_curry")
        } else {
            keys.add("bhorta:$norm")
        }
        return keys
    }

    private fun normalizeName(name: String): String {
        return name.trim().replace("\\s+".toRegex(), " ")
    }
}
