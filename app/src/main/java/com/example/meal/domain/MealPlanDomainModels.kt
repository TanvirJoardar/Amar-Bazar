package com.example.meal.domain

import com.example.meal.data.model.DayValidationStatus
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodType
import com.example.meal.data.model.MealPlanDayEntity
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

data class ParsedDayPlan(
    val date: String,
    val dayName: String,
    val weekNumber: Int,
    val mealType: String, // "normal" or "bhorta_day"
    val breakfastBaseItem: String,
    val breakfastItemIds: List<Long>,
    val breakfastLocked: Boolean = false,
    val lunchBaseItem: String,
    val lunchVegetableIds: List<Long>,
    val lunchCurryIds: List<Long>,
    val lunchBhortaIds: List<Long>,
    val lunchDalIncluded: Boolean,
    val lunchSaladIds: List<Long>,
    val lunchExtraIds: List<Long>,
    val lunchLocked: Boolean = false,
    val dinnerBaseItem: String,
    val dinnerItemIds: List<Long>,
    val dinnerLocked: Boolean = false
)

object MealJsonCodec {

    fun encodeIdList(ids: List<Long>): String {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeIdList(json: String): List<Long> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { idx ->
                parseSingleFoodId(arr.opt(idx), emptyMap(), emptyMap())
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeStringList(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { idx ->
                arr.optString(idx).takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun dayEntityToParsed(entity: MealPlanDayEntity): ParsedDayPlan {
        return ParsedDayPlan(
            date = entity.date,
            dayName = entity.dayName,
            weekNumber = entity.weekNumber,
            mealType = entity.mealType,
            breakfastBaseItem = entity.breakfastBaseItem,
            breakfastItemIds = decodeIdList(entity.breakfastItemIdsJson),
            breakfastLocked = entity.breakfastLocked,
            lunchBaseItem = entity.lunchBaseItem,
            lunchVegetableIds = decodeIdList(entity.lunchVegetableIdsJson),
            lunchCurryIds = decodeIdList(entity.lunchCurryIdsJson),
            lunchBhortaIds = decodeIdList(entity.lunchBhortaIdsJson),
            lunchDalIncluded = entity.lunchDalIncluded,
            lunchSaladIds = decodeIdList(entity.lunchSaladIdsJson),
            lunchExtraIds = decodeIdList(entity.lunchExtraIdsJson),
            lunchLocked = entity.lunchLocked,
            dinnerBaseItem = entity.dinnerBaseItem,
            dinnerItemIds = decodeIdList(entity.dinnerItemIdsJson),
            dinnerLocked = entity.dinnerLocked
        )
    }

    fun parsedToDayEntity(
        parsed: ParsedDayPlan,
        mealPlanId: Long,
        existingId: Long = 0L,
        errors: List<String> = emptyList(),
        isAccepted: Boolean = false
    ): MealPlanDayEntity {
        val status = when {
            isAccepted -> DayValidationStatus.ACCEPTED
            errors.isEmpty() -> DayValidationStatus.VALID
            else -> DayValidationStatus.INVALID
        }
        return MealPlanDayEntity(
            id = existingId,
            mealPlanId = mealPlanId,
            date = parsed.date,
            dayName = parsed.dayName,
            weekNumber = parsed.weekNumber,
            breakfastBaseItem = parsed.breakfastBaseItem.trim(),
            breakfastItemIdsJson = encodeIdList(parsed.breakfastItemIds),
            breakfastLocked = parsed.breakfastLocked,
            lunchBaseItem = parsed.lunchBaseItem.trim(),
            lunchVegetableIdsJson = encodeIdList(parsed.lunchVegetableIds),
            lunchCurryIdsJson = encodeIdList(parsed.lunchCurryIds),
            lunchBhortaIdsJson = encodeIdList(parsed.lunchBhortaIds),
            lunchDalIncluded = parsed.lunchDalIncluded,
            lunchSaladIdsJson = encodeIdList(parsed.lunchSaladIds),
            lunchExtraIdsJson = encodeIdList(parsed.lunchExtraIds),
            lunchLocked = parsed.lunchLocked,
            dinnerBaseItem = if (parsed.mealType == "bhorta_day" || parsed.dinnerItemIds.isNotEmpty()) {
                parsed.dinnerBaseItem.trim()
            } else {
                ""
            },
            dinnerItemIdsJson = encodeIdList(parsed.dinnerItemIds),
            dinnerLocked = parsed.dinnerLocked,
            mealType = parsed.mealType.ifBlank { "normal" },
            validationStatus = status,
            validationErrorsJson = encodeStringList(errors)
        )
    }

    fun parseAiMonthlyJson(
        rawJson: String,
        allFoods: List<FoodItemEntity> = emptyList()
    ): List<ParsedDayPlan> {
        val trimmedRaw = rawJson.trim()
        val trimmed = if (!trimmedRaw.startsWith("{") && !trimmedRaw.startsWith("[")) {
            val firstObj = trimmedRaw.indexOf('{')
            val firstArr = trimmedRaw.indexOf('[')
            val startIdx = listOf(firstObj, firstArr).filter { it >= 0 }.minOrNull() ?: -1
            if (startIdx >= 0) {
                val endChar = if (trimmedRaw[startIdx] == '[') ']' else '}'
                val endIdx = trimmedRaw.lastIndexOf(endChar)
                if (endIdx > startIdx) trimmedRaw.substring(startIdx, endIdx + 1).trim() else trimmedRaw
            } else {
                trimmedRaw
            }
        } else {
            trimmedRaw
        }
        val foodsById = allFoods.associateBy { it.id }
        val foodsByName = buildMap<String, FoodItemEntity> {
            allFoods.forEach { food ->
                val norm = normalizeDishName(food.name)
                if (!containsKey(norm)) put(norm, food)
            }
        }

        val result = mutableListOf<ParsedDayPlan>()

        if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (obj.has("days")) {
                    val weekNum = obj.optInt("weekNumber", i + 1)
                    val daysArr = obj.optJSONArray("days") ?: continue
                    for (dIdx in 0 until daysArr.length()) {
                        val dayObj = daysArr.optJSONObject(dIdx) ?: continue
                        result.add(parseDayObject(dayObj, weekNum, foodsById, foodsByName))
                    }
                } else {
                    result.add(parseDayObject(obj, 1, foodsById, foodsByName))
                }
            }
            return result
        }

        val root = JSONObject(trimmed)
        val weeksArray = root.optJSONArray("weeks")
        val wrappedDayObj = root.optJSONObject("day")
            ?: root.optJSONObject("updatedDay")
            ?: root.optJSONObject("meal")
            ?: root.optJSONObject("data")?.takeIf { it.has("breakfast") || it.has("lunch") || it.has("date") }
        if (weeksArray != null) {
            for (wIdx in 0 until weeksArray.length()) {
                val weekObj = weeksArray.optJSONObject(wIdx) ?: continue
                val weekNum = weekObj.optInt("weekNumber", wIdx + 1)
                val daysArray = weekObj.optJSONArray("days") ?: continue
                for (dIdx in 0 until daysArray.length()) {
                    val dayObj = daysArray.optJSONObject(dIdx) ?: continue
                    result.add(parseDayObject(dayObj, weekNum, foodsById, foodsByName))
                }
            }
        } else if (root.has("days") || root.has("mealPlan") || root.has("plan")) {
            val daysArray = root.optJSONArray("days")
                ?: root.optJSONArray("mealPlan")
                ?: root.optJSONArray("plan")
                ?: JSONArray()
            for (dIdx in 0 until daysArray.length()) {
                val dayObj = daysArray.optJSONObject(dIdx) ?: continue
                val dateStr = dayObj.optString("date", dayObj.optString("dayDate", ""))
                val dayNum = dateStr.split("-").lastOrNull()?.toIntOrNull() ?: (dIdx + 1)
                val weekNum = MealCalendarHelper.weekNumberForDay(dayNum)
                result.add(parseDayObject(dayObj, weekNum, foodsById, foodsByName))
            }
        } else if (wrappedDayObj != null) {
            val dateStr = wrappedDayObj.optString("date", wrappedDayObj.optString("dayDate", ""))
            val dayNum = dateStr.split("-").lastOrNull()?.toIntOrNull() ?: 1
            val weekNum = MealCalendarHelper.weekNumberForDay(dayNum)
            result.add(parseDayObject(wrappedDayObj, weekNum, foodsById, foodsByName))
        } else if (root.has("date") || root.has("dayDate") || root.has("breakfast") || root.has("lunch")) {
            val dateStr = root.optString("date", root.optString("dayDate", ""))
            val dayNum = dateStr.split("-").lastOrNull()?.toIntOrNull() ?: 1
            val weekNum = MealCalendarHelper.weekNumberForDay(dayNum)
            result.add(parseDayObject(root, weekNum, foodsById, foodsByName))
        }
        return result
    }

    private fun parseDayObject(
        dayObj: JSONObject,
        fallbackWeekNum: Int,
        foodsById: Map<Long, FoodItemEntity>,
        foodsByName: Map<String, FoodItemEntity>
    ): ParsedDayPlan {
        val date = dayObj.optString("date", dayObj.optString("dayDate", "")).trim()
        val dayOfMonth = date.split("-").lastOrNull()?.toIntOrNull()
        val computedWeek = if (dayOfMonth != null) MealCalendarHelper.weekNumberForDay(dayOfMonth) else fallbackWeekNum
        val dayName = dayObj.optString("dayName", "").ifBlank {
            MealCalendarHelper.bengaliDayName(date)
        }
        val rawMealType = dayObj.optString("mealType", dayObj.optString("type", "normal")).lowercase(Locale.US)
        val mealType = if (rawMealType == "bhorta" || rawMealType == "bhorta_day") "bhorta_day" else "normal"

        // Breakfast (supports JSONObject or direct Array/Number/String under "breakfast")
        val breakfastObj = dayObj.optJSONObject("breakfast")
        val breakfastIds = if (breakfastObj != null) {
            extractFlexibleSlotIds(
                breakfastObj,
                listOf("foodItemIds", "foodIds", "itemIds", "items", "foods", "dishes", "foodItemId", "id", "dish"),
                foodsById,
                foodsByName
            )
        } else {
            extractFromRawValue(dayObj.opt("breakfast"), foodsById, foodsByName)
        }

        // Lunch
        val lunchObj = dayObj.optJSONObject("lunch")
        var lunchVegIds = extractFlexibleSlotIds(
            lunchObj,
            listOf("vegetableItemIds", "vegetableIds", "vegetables", "vegItemIds", "vegIds", "bhajiIds", "vegetable"),
            foodsById,
            foodsByName
        )
        var lunchCurryIds = extractFlexibleSlotIds(
            lunchObj,
            listOf("curryItemIds", "curryIds", "curries", "proteinItemIds", "proteinIds", "mainItemIds", "curry", "protein"),
            foodsById,
            foodsByName
        )
        var lunchBhortaIds = extractFlexibleSlotIds(
            lunchObj,
            listOf("bhortaItemIds", "bhortaIds", "bhortas"),
            foodsById,
            foodsByName
        )
        var lunchSaladIds = extractFlexibleSlotIds(
            lunchObj,
            listOf("saladItemIds", "saladIds", "salads"),
            foodsById,
            foodsByName
        )
        var lunchExtraIds = extractFlexibleSlotIds(
            lunchObj,
            listOf("extraItemIds", "extraIds", "extras"),
            foodsById,
            foodsByName
        )
        var lunchDalIncluded = lunchObj?.let { obj ->
            when {
                obj.has("dalIncluded") -> obj.optBoolean("dalIncluded", false)
                obj.has("hasDal") -> obj.optBoolean("hasDal", false)
                obj.has("dal") -> obj.optBoolean("dal", false)
                else -> false
            }
        } ?: false

        // Fallback if AI put generic "foodItemIds" / "items" inside lunch instead of split keys
        if (lunchVegIds.isEmpty() && lunchCurryIds.isEmpty() && lunchBhortaIds.isEmpty()) {
            val genericLunchIds = if (lunchObj != null) {
                extractFlexibleSlotIds(
                    lunchObj,
                    listOf("foodItemIds", "foodIds", "itemIds", "items", "foods", "dishes"),
                    foodsById,
                    foodsByName
                )
            } else {
                extractFromRawValue(dayObj.opt("lunch"), foodsById, foodsByName)
            }
            if (genericLunchIds.isNotEmpty()) {
                val vegMutable = mutableListOf<Long>()
                val curryMutable = mutableListOf<Long>()
                val bhortaMutable = mutableListOf<Long>()
                val saladMutable = mutableListOf<Long>()
                val extraMutable = mutableListOf<Long>()
                for (id in genericLunchIds) {
                    val food = foodsById[id]
                    when {
                        food == null -> curryMutable.add(id)
                        food.isBhorta -> bhortaMutable.add(id)
                        food.isDal -> lunchDalIncluded = true
                        food.foodType == FoodType.SALAD -> saladMutable.add(id)
                        food.foodType == FoodType.EXTRA -> extraMutable.add(id)
                        food.foodType == FoodType.VEGETABLE_FRY -> vegMutable.add(id)
                        else -> curryMutable.add(id)
                    }
                }
                lunchVegIds = vegMutable
                lunchCurryIds = curryMutable
                lunchBhortaIds = bhortaMutable
                if (lunchSaladIds.isEmpty()) lunchSaladIds = saladMutable
                if (lunchExtraIds.isEmpty()) lunchExtraIds = extraMutable
            }
        }

        // Dinner (supports JSONObject or direct Array/Number/String under "dinner")
        val dinnerObj = dayObj.optJSONObject("dinner")
        val dinnerIds = if (dinnerObj != null) {
            extractFlexibleSlotIds(
                dinnerObj,
                listOf("foodItemIds", "foodIds", "itemIds", "items", "foods", "dishes", "curryItemIds", "vegetableItemIds", "foodItemId", "id", "dish"),
                foodsById,
                foodsByName
            )
        } else {
            extractFromRawValue(dayObj.opt("dinner"), foodsById, foodsByName)
        }

        return ParsedDayPlan(
            date = date,
            dayName = dayName,
            weekNumber = computedWeek,
            mealType = mealType,
            breakfastBaseItem = breakfastObj?.optString("baseItem", "")?.trim().orEmpty(),
            breakfastItemIds = breakfastIds,
            lunchBaseItem = lunchObj?.optString("baseItem", "")?.trim().orEmpty(),
            lunchVegetableIds = lunchVegIds,
            lunchCurryIds = lunchCurryIds,
            lunchBhortaIds = lunchBhortaIds,
            lunchDalIncluded = lunchDalIncluded,
            lunchSaladIds = lunchSaladIds,
            lunchExtraIds = lunchExtraIds,
            dinnerBaseItem = dinnerObj?.optString("baseItem", "")?.trim().orEmpty(),
            dinnerItemIds = dinnerIds
        )
    }

    private fun extractFlexibleSlotIds(
        obj: JSONObject?,
        candidateKeys: List<String>,
        foodsById: Map<Long, FoodItemEntity>,
        foodsByName: Map<String, FoodItemEntity>
    ): List<Long> {
        if (obj == null) return emptyList()
        for (key in candidateKeys) {
            if (!obj.has(key) || obj.isNull(key)) continue
            val extracted = extractFromRawValue(obj.opt(key), foodsById, foodsByName)
            if (extracted.isNotEmpty()) return extracted
        }
        return emptyList()
    }

    private fun extractFromRawValue(
        raw: Any?,
        foodsById: Map<Long, FoodItemEntity>,
        foodsByName: Map<String, FoodItemEntity>
    ): List<Long> {
        if (raw == null || raw == JSONObject.NULL) return emptyList()
        return when (raw) {
            is JSONArray -> (0 until raw.length()).mapNotNull { idx ->
                parseSingleFoodId(raw.opt(idx), foodsById, foodsByName)
            }
            is String -> {
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) return emptyList()
                val single = parseSingleFoodId(trimmed, foodsById, foodsByName)
                if (single != null) {
                    listOf(single)
                } else if ("," in trimmed) {
                    trimmed.split(",").mapNotNull { part ->
                        parseSingleFoodId(part.trim(), foodsById, foodsByName)
                    }
                } else {
                    emptyList()
                }
            }
            else -> listOfNotNull(parseSingleFoodId(raw, foodsById, foodsByName))
        }
    }

    private fun parseSingleFoodId(
        raw: Any?,
        foodsById: Map<Long, FoodItemEntity>,
        foodsByName: Map<String, FoodItemEntity>
    ): Long? {
        return when (raw) {
            is Number -> raw.toLong()
            is JSONObject -> {
                val directId = listOf("id", "foodId", "foodItemId", "itemId")
                    .firstNotNullOfOrNull { k ->
                        if (raw.has(k) && !raw.isNull(k)) parseSingleFoodId(raw.opt(k), foodsById, foodsByName) else null
                    }
                if (directId != null) return directId
                val nameCandidate = listOf("name", "foodName", "title", "dish")
                    .firstNotNullOfOrNull { k -> raw.optString(k).takeIf { it.isNotBlank() } }
                if (nameCandidate != null) {
                    foodsByName[normalizeDishName(nameCandidate)]?.id
                } else {
                    null
                }
            }
            is String -> {
                val s = raw.trim()
                if (s.isEmpty()) return null
                s.toLongOrNull()?.let { return it }
                s.removePrefix("item_").removePrefix("#").toLongOrNull()?.let { return it }
                // Handle "12:রুটি ভাজি" or "12 - রুটি ভাজি"
                val leadingDigits = Regex("^(\\d+)\\s*[:\\-\\.]").find(s)?.groupValues?.getOrNull(1)?.toLongOrNull()
                if (leadingDigits != null) return leadingDigits
                // Fallback to dish name lookup
                val cleanName = normalizeDishName(s)
                foodsByName[cleanName]?.id
            }
            else -> null
        }
    }

    private fun normalizeDishName(name: String): String {
        return name.trim().lowercase(Locale.US).replace("\\s+".toRegex(), " ")
    }
}

data class WeekRange(
    val weekNumber: Int,
    val startDate: String,
    val endDate: String,
    val dayCount: Int
)

object MealCalendarHelper {

    fun daysInMonth(month: Int, year: Int): Int {
        return YearMonth.of(year, month).lengthOfMonth()
    }

    fun weekNumberForDay(dayOfMonth: Int): Int {
        return ((dayOfMonth - 1) / 7) + 1
    }

    fun allDatesInMonth(month: Int, year: Int): List<String> {
        val ym = YearMonth.of(year, month)
        return (1..ym.lengthOfMonth()).map { day ->
            ym.atDay(day).toString()
        }
    }

    fun weekRangesForMonth(month: Int, year: Int): List<WeekRange> {
        val ym = YearMonth.of(year, month)
        val total = ym.lengthOfMonth()
        val ranges = mutableListOf<WeekRange>()
        var weekNum = 1
        var start = 1
        while (start <= total) {
            val end = minOf(start + 6, total)
            ranges.add(
                WeekRange(
                    weekNumber = weekNum,
                    startDate = ym.atDay(start).toString(),
                    endDate = ym.atDay(end).toString(),
                    dayCount = (end - start) + 1
                )
            )
            weekNum++
            start += 7
        }
        return ranges
    }

    fun bengaliDayName(dateIso: String): String {
        return try {
            val d = LocalDate.parse(dateIso)
            when (d.dayOfWeek) {
                DayOfWeek.SATURDAY -> "শনিবার"
                DayOfWeek.SUNDAY -> "রবিবার"
                DayOfWeek.MONDAY -> "সোমবার"
                DayOfWeek.TUESDAY -> "মঙ্গলবার"
                DayOfWeek.WEDNESDAY -> "বুধবার"
                DayOfWeek.THURSDAY -> "বৃহস্পতিবার"
                DayOfWeek.FRIDAY -> "শুক্রবার"
            }
        } catch (_: Exception) {
            dateIso
        }
    }

    fun englishDayName(dateIso: String): String {
        return try {
            LocalDate.parse(dateIso).dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        } catch (_: Exception) {
            ""
        }
    }

    fun previousMonthAndYear(month: Int, year: Int): Pair<Int, Int> {
        return if (month <= 1) Pair(12, year - 1) else Pair(month - 1, year)
    }

    fun defaultWeekForMonth(month: Int, year: Int, today: LocalDate = LocalDate.now()): Int {
        return if (today.year == year && today.monthValue == month) {
            weekNumberForDay(today.dayOfMonth)
        } else {
            1
        }
    }

    fun defaultWeekForDates(dates: List<String>, today: LocalDate = LocalDate.now()): Int {
        if (dates.isEmpty()) return 1
        val todayIso = today.toString()
        val idx = dates.indexOf(todayIso)
        return if (idx >= 0) (idx / 7) + 1 else 1
    }
}
