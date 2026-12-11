package com.example.meal.domain

import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity

object MealPlanPromptBuilder {

    fun buildMonthlyPrompt(
        month: Int,
        year: Int,
        categories: List<FoodCategoryEntity>,
        activeFoods: List<FoodItemEntity>,
        previousMonthLastDay: ParsedDayPlan? = null,
        lockedDays: List<ParsedDayPlan> = emptyList()
    ): String {
        val totalDays = MealCalendarHelper.daysInMonth(month, year)
        val weekRanges = MealCalendarHelper.weekRangesForMonth(month, year)
        val catalogText = buildCatalogText(categories, activeFoods)

        val prevMonthContext = if (previousMonthLastDay != null) {
            buildString {
                appendLine("PREVIOUS MONTH FINAL DAY (${previousMonthLastDay.date}) — DO NOT REPEAT ANY OF THESE ITEMS, EQUIVALENT PREPARATIONS, DAL, OR RESTRICTED TYPES (FISH/MEAT/EGG/BHORTA) ON DAY 1 (${year}-${String.format("%02d", month)}-01):")
                appendLine(formatDaySummary(previousMonthLastDay, activeFoods.associateBy { it.id }))
            }
        } else {
            "No previous month plan exists."
        }

        val lockedContext = buildLockedDaysContext(lockedDays)

        return """
You are a Bangladeshi family meal planner AI. Generate a complete monthly meal plan for Month=$month, Year=$year ($totalDays days total) strictly as valid JSON using ONLY the numeric food IDs provided in the database catalog below.

CRITICAL OUTPUT REQUIREMENT:
Return ONLY raw valid JSON matching the exact schema below. Do NOT output markdown code fences, comments, or extra text.

WEEKLY STRUCTURE FOR $year-${String.format("%02d", month)}:
${weekRanges.joinToString("\n") { "Week ${it.weekNumber}: ${it.startDate} to ${it.endDate} (${it.dayCount} days)" }}

$prevMonthContext

$lockedContext

MANDATORY MEAL STRUCTURE & RULES (EVERY RULE IS VALIDATED PROGRAMMATICALLY):
1. CHRONOLOGICAL DAYS: Every calendar day from $year-${String.format("%02d", month)}-01 to $year-${String.format("%02d", month)}-${String.format("%02d", totalDays)} MUST appear in chronological order grouped into 7-day weeks (last week may have fewer than 7 days).
2. BREAKFAST (সকালের খাবার):
   - Do NOT mention or add "রুটি" or "ভাত" anywhere.
   - foodItemIds MUST contain EXACTLY ONE id from Breakfast categories (mealSlot=BREAKFAST or ANY, NEVER Lunch-only items, Bhorta, Fish, or Meat).
   - Must NOT be the same dish or equivalent preparation as that day's Lunch vegetable/fry, Lunch curry, or Dinner.
   - Maintain variety across consecutive days.
3. NORMAL DAY LUNCH (mealType="normal"):
   - Do NOT mention or add "ভাত" anywhere.
   - vegetableItemIds: EXACTLY ONE id (a Vegetable/Fry item; NO fish, NO meat, NO bhorta).
   - curryItemIds: 1 curry dish with protein following this STRICT rule:
     * If you pick a Vegetable Curry (from LUNCH_CURRY like ফুলকপি, লাউ, পটল, বেগুন, শিম, etc.), you MUST ALSO include EITHER 1 Fish ID (from মাছ items) OR 1 Egg ID (ডিম) in curryItemIds! Never leave a plain vegetarian curry without Fish or Egg on a normal day!
     * Or pick 1 standalone Fish ID, 1 Egg curry ID (e.g. ডিম ডাল, ডিম আলু, ডিম), OR 1 Meat/Animal ID (e.g. গরুর মাংস, গরুর কলিজা, গরুর ফেফসা, গরুর মগজ, খাসির পা, ভুঁড়ি, ব্রয়লার মুরগি, সোনালী মুরগি, হাঁস).
     * If a Meat/Animal item is chosen, do NOT add Fish or Egg.
     * NEVER mix Fish + Meat, Fish + Egg, Meat + Egg, or multiple Fish/Meat/Egg IDs on the same lunch.
     * Rotate Fish days, Meat days, Egg days, and Bhorta Days (e.g., Fish -> Meat -> Egg -> Bhorta Day -> Fish...) so Fish, Meat, Egg, or Bhorta NEVER repeat on consecutive days!
   - bhortaItemIds: [] (MUST BE EMPTY on normal days).
   - dalIncluded: boolean (true occasionally, NEVER true on two consecutive days, and MUST be false on the day immediately before a bhorta_day).
   - saladItemIds / extraItemIds: optional Salad IDs (শসা, গাজর, লেবু) occasionally.
4. NORMAL DAY DINNER (mealType="normal") — VERY IMPORTANT:
   - ON NORMAL DAYS, DO NOT GENERATE ANY DINNER ITEM!
   - Set "dinner": { "foodItemIds": [] } on EVERY "normal" day.
5. SPECIAL BHORTA DAY (mealType="bhorta_day" — include ~3 to 5 non-consecutive Bhorta Days across the month):
   - Do NOT mention or add "ভাত" anywhere.
   - lunch.bhortaItemIds: EXACTLY TWO DIFFERENT Bhorta item IDs (BHORTA flag; মাছ ভর্তা is type BHORTA and allowed here).
   - lunch.dalIncluded: true (MANDATORY).
   - lunch.vegetableItemIds: [] (MUST BE EMPTY).
   - lunch.curryItemIds: [] (MUST BE EMPTY — NO separate fish curry, NO meat, NO egg, NO normal curry).
   - dinner: { "foodItemIds": [<EXACTLY ONE VEGETARIAN CURRY ID>] }.
   - Bhorta-day dinner MUST contain EXACTLY ONE vegetarian curry (VEG flag, NEVER ডিম ডাল, ডিম আলু, মুড়ো ঘণ্টো, fish, meat, skin-fry, bhorta, or ডাল).
6. CONSECUTIVE-DAY RESTRICTIONS (checked across ALL meals of each day, across Week 1->2->3->4->5 boundaries, AND from previous month's final day):
   - NO fish (including মাছ items and মুড়ো ঘণ্টো; note মাছ ভর্তা is Bhorta only) on two consecutive days (across all meals).
   - NO meat (from মাংস items) on two consecutive days (across all meals).
   - NO egg-based meal on two consecutive days (across all meals, e.g., ডিম ভাজি / ডিম দিয়ে ভাত ভাজি / ডিম / ডিম ডাল / ডিম আলু).
   - NO bhorta on two consecutive days.
   - NO dal (dalIncluded=true) on two consecutive days.
7. MEAT DAY & SKIN FRY RESTRICTION:
   - On ANY day that has meat in any meal, NEVER include চামড়া ভাজি (SKIN_FRY) anywhere on that day. (চামড়া ভাজি can be used on fish/egg days, not meat days.)
8. SAME-DAY DUPLICATION:
   - Breakfast item MUST NOT be the same item or equivalent food preparation as lunch vegetable/fry, lunch curry, or Bhorta-day dinner. Avoid duplicating dishes or preparations within a day.
9. PREVIOUS-DAY DUPLICATION (STRICT MANDATORY RULE):
   - NO food item ID, dish name, or equivalent food preparation appearing in ANY meal of Day D-1 (Breakfast, Lunch Veg, Lunch Curry, Bhorta, Dal, Salad, Extra, or Dinner) may appear ANYWHERE on Day D!
   - Consider identical ingredients and equivalent preparations as duplicates (e.g., পটল vs পটল ভাজি, মিষ্টি কুমড়া vs মিষ্টি কুমড়া ভাজি, ঢেঁড়স ভাজি vs ভেন্ডি, ফুলকপি vs ফুলকপি-আলু ভাজি, পাতাকপি vs পাতাকপি-ডাল ভাজি, শিম vs শিম আলু ভাজি, বরবটি vs বরবটি আলু ভাজি, পালং শাক vs ডাল দিয়ে পালং শাক, বেগুন vs মুলা-বেগুন).
10. VARIETY & DISTRIBUTION:
   - Distribute fish, meat, eggs, bhorta days, and vegetarian dishes balanced throughout the month without repetitive combinations or overusing the same vegetable/curry.
11. CHECKLIST-ONLY CATALOG: Never invent food IDs. The catalog below contains ONLY the user's selected (checked) items. ONLY use integer IDs listed below.

USER-SELECTED CHECKLIST FOOD CATALOG (ONLY USE THESE INTEGER IDs):
$catalogText

REQUIRED JSON SCHEMA (SHOWING BOTH NORMAL DAY AND BHORTA DAY — DO NOT INCLUDE "রুটি" OR "ভাত"):
{
  "month": $month,
  "year": $year,
  "weeks": [
    {
      "weekNumber": 1,
      "startDate": "YYYY-MM-DD",
      "endDate": "YYYY-MM-DD",
      "days": [
        {
          "date": "YYYY-MM-DD",
          "dayName": "Tuesday",
          "mealType": "normal",
          "breakfast": { "foodItemIds": [1] },
          "lunch": {
            "vegetableItemIds": [25],
            "curryItemIds": [33, 59],
            "bhortaItemIds": [],
            "dalIncluded": false,
            "saladItemIds": [],
            "extraItemIds": []
          },
          "dinner": { "foodItemIds": [] }
        },
        {
          "date": "YYYY-MM-DD",
          "dayName": "Wednesday",
          "mealType": "bhorta_day",
          "breakfast": { "foodItemIds": [7] },
          "lunch": {
            "vegetableItemIds": [],
            "curryItemIds": [],
            "bhortaItemIds": [20, 21],
            "dalIncluded": true,
            "saladItemIds": [],
            "extraItemIds": []
          },
          "dinner": { "foodItemIds": [33] }
        }
      ]
    }
  ]
}
""".trimIndent()
    }

    fun buildTargetedCorrectionPrompt(
        month: Int,
        year: Int,
        categories: List<FoodCategoryEntity>,
        activeFoods: List<FoodItemEntity>,
        currentDays: List<ParsedDayPlan>,
        validationResult: MealValidationResult,
        previousMonthLastDay: ParsedDayPlan? = null
    ): String {
        val foodMap = activeFoods.associateBy { it.id }
        val catalogText = buildCatalogText(categories, activeFoods)
        val errorDates = validationResult.dayErrors.keys.toSet() + validationResult.missingDates.toSet()
        val prevDayCtx = previousMonthLastDay?.let {
            "Previous month last day (${it.date}): ${formatDaySummary(it, foodMap)}\n"
        }.orEmpty()

        val existingDaysSummary = currentDays.joinToString("\n") { day ->
            val marker = if (day.date in errorDates) " [NEEDS FIX]" else ""
            val lockedMarker = buildString {
                if (day.breakfastLocked) append(" [LOCK_BREAKFAST]")
                if (day.lunchLocked) append(" [LOCK_LUNCH]")
                if (day.dinnerLocked) append(" [LOCK_DINNER]")
            }
            "${day.date} (Week ${day.weekNumber}, type=${day.mealType})$marker$lockedMarker: " +
                "B=${day.breakfastItemIds}, LVeg=${day.lunchVegetableIds}, LCurry=${day.lunchCurryIds}, " +
                "LBhorta=${day.lunchBhortaIds}, Dal=${day.lunchDalIncluded}, Salad=${day.lunchSaladIds}, " +
                "Extra=${day.lunchExtraIds}, D=${day.dinnerItemIds}"
        }

        val errorsText = validationResult.allErrorsForUi().joinToString("\n") { "- $it" }

        return """
Fix ONLY the invalid or missing days in this meal plan for Month=$month, Year=$year, while keeping valid days and all [LOCK_*] meals unchanged unless needed to resolve an adjacent-day conflict.
Return ONLY raw valid JSON matching the schema below containing ALL days of the month.

CRITICAL RULE CHECKLIST FOR FIXES:
- Do NOT include "রুটি" or "ভাত" anywhere; list only the dish IDs.
- ONLY use checked/active IDs from the catalog below.
- On "normal" days: breakfast.foodItemIds=[1 Breakfast ID], lunch.vegetableItemIds=[1 Veg ID], lunch.curryItemIds=[1 veg curry ID + 1 Fish/Egg ID, OR 1 standalone Fish/Egg/Meat ID — NEVER a plain veg curry without Fish/Egg/Meat!], lunch.bhortaItemIds=[], and dinner.foodItemIds MUST BE [] (EMPTY — DO NOT generate dinner on normal days).
- On "bhorta_day": lunch.vegetableItemIds=[], lunch.curryItemIds=[], lunch.bhortaItemIds=[at least 2 distinct Bhorta IDs], lunch.dalIncluded=true, and dinner MUST have {"foodItemIds": [EXACTLY 1 vegetarian curry ID — NO fish/meat/egg/dal]}.
- NEVER repeat fish, meat, egg, bhorta, or dal (dalIncluded=true) on two consecutive days (rotate Fish -> Meat -> Egg -> Bhorta Day).
- NEVER repeat any food ID, dish name, or equivalent preparation from Day D-1 anywhere in Day D.
- NEVER put চামড়া ভাজি on any day that has meat.
- Breakfast item must NOT match Lunch veg/curry or Dinner preparation on the same day.

$prevDayCtx
VALIDATION ERRORS FOUND BY LOCAL ENGINE:
$errorsText

CURRENT PLAN SUMMARY:
$existingDaysSummary

REQUIRED JSON SCHEMA:
{
  "month": $month,
  "year": $year,
  "weeks": [
    {
      "weekNumber": 1,
      "days": [
        {
          "date": "YYYY-MM-DD",
          "dayName": "Tuesday",
          "mealType": "normal",
          "breakfast": { "foodItemIds": [1] },
          "lunch": { "vegetableItemIds": [25], "curryItemIds": [33, 59], "bhortaItemIds": [], "dalIncluded": false, "saladItemIds": [], "extraItemIds": [] },
          "dinner": { "foodItemIds": [] }
        }
      ]
    }
  ]
}

USER-SELECTED CHECKLIST FOOD CATALOG (ONLY USE THESE INTEGER IDs):
$catalogText
""".trimIndent()
    }

    fun buildSingleWeekRegeneratePrompt(
        month: Int,
        year: Int,
        weekRange: WeekRange,
        categories: List<FoodCategoryEntity>,
        activeFoods: List<FoodItemEntity>,
        dayBeforeWeek: ParsedDayPlan?,
        dayAfterWeek: ParsedDayPlan?,
        lockedDaysInWeek: List<ParsedDayPlan>
    ): String {
        val foodMap = activeFoods.associateBy { it.id }
        val catalogText = buildCatalogText(categories, activeFoods)
        val beforeCtx = dayBeforeWeek?.let {
            "DAY IMMEDIATELY BEFORE THIS WEEK (${it.date}) — DO NOT REPEAT ITS ITEMS, EQUIVALENT PREPARATIONS, DAL, OR FISH/MEAT/EGG/BHORTA ON ${weekRange.startDate}:\n${formatDaySummary(it, foodMap)}"
        } ?: "No previous day constraint before this week."
        val afterCtx = dayAfterWeek?.let {
            "DAY IMMEDIATELY AFTER THIS WEEK (${it.date}) — LAST DAY OF THIS WEEK (${weekRange.endDate}) MUST NOT REPEAT ITS ITEMS, EQUIVALENT PREPARATIONS, DAL, OR FISH/MEAT/EGG/BHORTA:\n${formatDaySummary(it, foodMap)}"
        } ?: "No following day constraint after this week."
        val lockedCtx = buildLockedDaysContext(lockedDaysInWeek)

        return """
Generate meals ONLY for Week ${weekRange.weekNumber} (${weekRange.startDate} to ${weekRange.endDate}, ${weekRange.dayCount} days) of Month=$month, Year=$year.
Return ONLY raw valid JSON using the schema {"month":$month,"year":$year,"weeks":[{"weekNumber":${weekRange.weekNumber},"startDate":"${weekRange.startDate}","endDate":"${weekRange.endDate}","days":[...]}]}.

$beforeCtx

$afterCtx

$lockedCtx

MANDATORY RULES:
- Do NOT mention "রুটি" or "ভাত" anywhere; ONLY use active checklist IDs below.
- Breakfast: EXACTLY 1 Breakfast category ID (not same as Lunch/Dinner).
- Normal days (mealType="normal"): Lunch 1 veg/fry ID, curryItemIds=[1 veg curry ID + 1 Fish/Egg ID, OR 1 standalone Fish/Egg/Meat ID], bhortaItemIds=[], and dinner.foodItemIds MUST BE [] (NO dinner on normal days).
- Bhorta days (mealType="bhorta_day"): Lunch vegetableItemIds=[], curryItemIds=[], >=2 distinct bhortaItemIds, dalIncluded=true, AND dinner={"foodItemIds":[EXACTLY 1 vegetarian curry ID]}.
- Consecutive restrictions: NO fish, NO meat, NO egg, NO bhorta, NO dal (dalIncluded=true) on two consecutive days.
- NO চামড়া ভাজি on a meat day.
- NO item or equivalent preparation repeated from the previous day in any meal.

USER-SELECTED CHECKLIST FOOD CATALOG (ONLY USE THESE INTEGER IDs):
$catalogText
""".trimIndent()
    }

    fun buildSingleDayRegeneratePrompt(
        month: Int,
        year: Int,
        targetDate: String,
        targetErrors: List<String>,
        currentDays: List<ParsedDayPlan>,
        categories: List<FoodCategoryEntity>,
        activeFoods: List<FoodItemEntity>,
        previousMonthLastDay: ParsedDayPlan? = null,
        previousAttemptFeedback: String? = null
    ): String {
        val sortedDays = currentDays.sortedBy { it.date }
        val targetIndex = sortedDays.indexOfFirst { it.date == targetDate }
        val targetDay = sortedDays.getOrNull(targetIndex)
        val prevDay = when {
            targetIndex > 0 -> sortedDays[targetIndex - 1]
            targetIndex == 0 -> previousMonthLastDay
            else -> null
        }
        val nextDay = if (targetIndex >= 0 && targetIndex + 1 < sortedDays.size) {
            sortedDays[targetIndex + 1]
        } else {
            null
        }

        val foodMap = activeFoods.associateBy { it.id }
        val catalogText = buildCatalogText(categories, activeFoods)

        val fullListContext = sortedDays.joinToString("\n") { day ->
            val tag = when (day.date) {
                targetDate -> " [TARGET DAY TO REGENERATE]"
                prevDay?.date -> " [PREVIOUS DAY]"
                nextDay?.date -> " [NEXT DAY]"
                else -> ""
            }
            "${day.date} (${day.dayName})$tag -> ${formatDaySummary(day, foodMap)}"
        }

        val prevMonthCtx = if (targetIndex == 0 && previousMonthLastDay != null) {
            "PREVIOUS MONTH FINAL DAY (${previousMonthLastDay.date}): ${formatDaySummary(previousMonthLastDay, foodMap)}\n"
        } else {
            ""
        }

        val errorsText = if (targetErrors.isEmpty()) {
            "- Refresh with a valid meal combination that satisfies all rules."
        } else {
            targetErrors.joinToString("\n") { "- $it" }
        }

        val targetDayName = targetDay?.dayName ?: MealCalendarHelper.bengaliDayName(targetDate)
        val currentBrokenSummary = targetDay?.let { formatDaySummary(it, foodMap) } ?: "empty"
        val retryNote = if (!previousAttemptFeedback.isNullOrBlank()) {
            "\nIMPORTANT RETRY WARNING:\n$previousAttemptFeedback\n"
        } else {
            ""
        }

        return """
Regenerate ONLY the single day $targetDate ($targetDayName) of Month=$month, Year=$year to fix its rule violations.
Do NOT regenerate or return any other day. Return ONLY a single raw valid JSON object for $targetDate matching the exact schema below (no markdown code fences or extra text).

RULE VIOLATIONS FOUND ON $targetDate:
$errorsText
$retryNote
CURRENT BROKEN ITEMS ON $targetDate (YOU MUST REPLACE/CHANGE THESE — DO NOT RETURN THIS IDENTICAL COMBINATION):
$currentBrokenSummary

$prevMonthCtx
FULL CURRENT MEAL LIST GENERATED FOR THIS MONTH (READ THIS CAREFULLY SO $targetDate FITS CLEANLY AND DOES NOT CONFLICT WITH ${prevDay?.date ?: "previous day"} OR ${nextDay?.date ?: "next day"}):
$fullListContext

MANDATORY RULES FOR $targetDate:
- You MUST change the violating/broken meal slot(s) on $targetDate and choose DIFFERENT valid IDs from USER-SELECTED CHECKLIST FOOD CATALOG below.
- Do NOT mention "রুটি" or "ভাত" anywhere; ONLY use integer IDs from USER-SELECTED CHECKLIST FOOD CATALOG below.
- BREAKFAST: foodItemIds MUST contain EXACTLY ONE id from Breakfast categories (not same/equivalent as today's Lunch/Dinner, or previous/next day's items).
- NORMAL DAY (mealType="normal"):
  * lunch.vegetableItemIds: EXACTLY ONE veg/fry ID (no fish, meat, bhorta).
  * lunch.curryItemIds: 1 veg curry ID + 1 Fish/Egg ID, OR 1 standalone Fish/Egg/Meat ID (never plain veg curry without Fish/Egg/Meat, and never mix Fish+Meat/Egg).
  * lunch.bhortaItemIds: [], dinner.foodItemIds: [] (NO dinner on normal days!).
- BHORTA DAY (mealType="bhorta_day"):
  * lunch.vegetableItemIds: [], lunch.curryItemIds: [], lunch.bhortaItemIds: >= 2 distinct Bhorta IDs, lunch.dalIncluded: true.
  * dinner.foodItemIds: [EXACTLY ONE vegetarian curry ID — NO fish/meat/egg/dal/bhorta].
- CONSECUTIVE CONSTRAINTS AGAINST BOTH PREVIOUS DAY (${prevDay?.date ?: "none"}) AND NEXT DAY (${nextDay?.date ?: "none"}):
  * NO fish (including মাছ ভর্তা) if previous day or next day has fish.
  * NO meat (including চামড়া ভাজি) if previous day or next day has meat.
  * NO egg-based item (ডিম ভাজি / ডিম দিয়ে ভাত ভাজি / ডিম / ডিম ডাল / ডিম আলু) if previous day or next day has egg.
  * NO bhorta if previous day or next day has bhorta.
  * NO dal (dalIncluded=true) if previous day or next day has dal (dalIncluded=true or ডাল ডাল-ভর্তা/ডিম ডাল — Note: to be completely safe, if previous or next day has Dal or ডিম ডাল, set dalIncluded=false!).
  * NO item ID, dish name, or equivalent preparation repeated from previous day or next day, and NO চামড়া ভাজি on a meat day.

REQUIRED JSON SCHEMA FOR THIS SINGLE DAY:
{
  "date": "$targetDate",
  "dayName": "$targetDayName",
  "mealType": "normal",
  "breakfast": { "foodItemIds": [1] },
  "lunch": {
    "vegetableItemIds": [25],
    "curryItemIds": [33, 59],
    "bhortaItemIds": [],
    "dalIncluded": false,
    "saladItemIds": [],
    "extraItemIds": []
  },
  "dinner": { "foodItemIds": [] }
}

USER-SELECTED CHECKLIST FOOD CATALOG (ONLY USE THESE INTEGER IDs):
$catalogText
""".trimIndent()
    }

    private fun buildCatalogText(
        categories: List<FoodCategoryEntity>,
        activeFoods: List<FoodItemEntity>
    ): String {
        val grouped = activeFoods.groupBy { it.categoryId }
        return categories.filter { it.isActive }.joinToString("\n") { cat ->
            val items = grouped[cat.id].orEmpty()
            if (items.isEmpty()) {
                ""
            } else {
                val itemsLine = items.joinToString(", ") { f ->
                    val flags = buildList {
                        add(f.foodType)
                        if (f.containsFish) add("FISH")
                        if (f.containsMeat) add("MEAT")
                        if (f.containsEgg) add("EGG")
                        if (f.isBhorta) add("BHORTA")
                        if (f.isDal) add("DAL")
                        if (f.isSkinFry) add("SKIN_FRY")
                        if (f.isVegetarian) add("VEG")
                    }.joinToString("|")
                    "${f.id}:${f.name}[$flags]"
                }
                "Category(${cat.categoryType}, slot=${cat.mealSlot}): ${cat.name} -> $itemsLine"
            }
        }.trim()
    }

    private fun buildLockedDaysContext(lockedDays: List<ParsedDayPlan>): String {
        val relevant = lockedDays.filter { it.breakfastLocked || it.lunchLocked || it.dinnerLocked }
        if (relevant.isEmpty()) return ""
        return buildString {
            appendLine("MANUALLY LOCKED MEALS (YOU MUST KEEP THESE EXACT IDs):")
            relevant.forEach { d ->
                if (d.breakfastLocked) appendLine("- ${d.date} breakfast: ${d.breakfastItemIds}")
                if (d.lunchLocked) appendLine("- ${d.date} lunch (type=${d.mealType}): veg=${d.lunchVegetableIds}, curry=${d.lunchCurryIds}, bhorta=${d.lunchBhortaIds}, dal=${d.lunchDalIncluded}, salad=${d.lunchSaladIds}, extra=${d.lunchExtraIds}")
                if (d.dinnerLocked) appendLine("- ${d.date} dinner: ${d.dinnerItemIds}")
            }
        }
    }

    private fun formatDaySummary(day: ParsedDayPlan, foodMap: Map<Long, FoodItemEntity>): String {
        fun names(ids: List<Long>) = ids.mapNotNull { id -> foodMap[id]?.let { "$id:${it.name}" } }.joinToString(", ")
        return "Type=${day.mealType}, Breakfast=[${names(day.breakfastItemIds)}], LunchVeg=[${names(day.lunchVegetableIds)}], LunchCurry=[${names(day.lunchCurryIds)}], LunchBhorta=[${names(day.lunchBhortaIds)}], Dal=${day.lunchDalIncluded}, Salad=[${names(day.lunchSaladIds)}], Extra=[${names(day.lunchExtraIds)}], Dinner=[${names(day.dinnerItemIds)}]"
    }
}
