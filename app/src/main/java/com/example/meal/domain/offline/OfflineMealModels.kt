package com.example.meal.domain.offline

import com.example.meal.data.model.CategoryType
import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodType
import com.example.meal.domain.MealCalendarHelper
import com.example.meal.domain.ParsedDayPlan
import java.util.Locale

enum class OfflineFoodGroup(val labelBn: String) {
    BREAKFAST("সকালের খাবার"),
    BHORTA("ভর্তা"),
    FRY("ভাজি"),
    CURRY("তরকারি"),
    MEAT("মাংস"),
    EGG("ডিম"),
    FISH("মাছ"),
    SALAD("সালাদ"),
    DAL("ডাল")
}

enum class OfflineFoodRuleType {
    VEG,
    EGG,
    MEAT,
    FISH,
    DAL,
    BHORTA,
    OTHER
}

enum class DayKind {
    NORMAL,
    BHORTA
}

enum class LunchCombo(val labelBn: String) {
    MEAT("মাংস"),
    FISH("মাছ"),
    EGG("ডিম")
}

enum class OfflinePlanType(val labelBn: String) {
    MONTH("মাসিক"),
    WEEK("সাপ্তাহিক"),
    CUSTOM("কাস্টম দিন")
}

private val CANONICAL_STRIP_REGEX = Regex("দিয়ে|দিয়া|রান্না|ভাজি|তরকারি")
private val WHITESPACE_REGEX = Regex("\\s+")
private val BREAKFAST_OTHER_CODES = setOf("B02", "B03", "B04", "B05", "B06", "B17")
private val BREAKFAST_OTHER_NAMES = setOf("দুধ দিয়ে রুটি", "হোটেল থেকে ডাল ভাজি", "ধাপড়া", "সেমাই", "সুজি", "রাতের তরকারি")

fun canonicalDishName(name: String): String {
    return name
        .lowercase(Locale.ROOT)
        .replace(WHITESPACE_REGEX, "")
        .replace(CANONICAL_STRIP_REGEX, "")
}

data class OfflineFoodItem(
    val id: Long,
    val itemCode: String,
    val name: String,
    val group: OfflineFoodGroup,
    val type: OfflineFoodRuleType,
    val selected: Boolean = true,
    val canonical: String = canonicalDishName(name),
    val isSkinFry: Boolean = false
)

data class OfflineLunch(
    val fry: OfflineFoodItem? = null,
    val main: List<OfflineFoodItem> = emptyList(),
    val bhortas: List<OfflineFoodItem> = emptyList(),
    val dal: OfflineFoodItem? = null,
    val salad: OfflineFoodItem? = null
)

data class OfflineDayPlan(
    val date: String,
    val kind: DayKind,
    val breakfast: OfflineFoodItem,
    val lunch: OfflineLunch,
    val dinner: OfflineFoodItem? = null
) {
    fun toParsedDayPlan(): ParsedDayPlan {
        val dayNum = date.split("-").lastOrNull()?.toIntOrNull() ?: 1
        return ParsedDayPlan(
            date = date,
            dayName = MealCalendarHelper.bengaliDayName(date),
            weekNumber = MealCalendarHelper.weekNumberForDay(dayNum),
            mealType = if (kind == DayKind.BHORTA) "bhorta_day" else "normal",
            breakfastBaseItem = "",
            breakfastItemIds = listOf(breakfast.id),
            lunchBaseItem = "ভাত",
            lunchVegetableIds = listOfNotNull(lunch.fry?.id),
            lunchCurryIds = lunch.main.map { it.id },
            lunchBhortaIds = lunch.bhortas.map { it.id },
            lunchDalIncluded = lunch.dal != null,
            lunchSaladIds = listOfNotNull(lunch.salad?.id),
            lunchExtraIds = emptyList(),
            dinnerBaseItem = "",
            dinnerItemIds = listOfNotNull(dinner?.id)
        )
    }
}

data class OfflineMealPlanSettings(
    val planType: OfflinePlanType = OfflinePlanType.MONTH,
    val monthKey: String,
    val weekStartDate: String,
    val customStartDate: String,
    val customDays: Int = 14,
    val dalMin: Int = 2,
    val saladProb: Double = 0.4,
    val maxAttempts: Int = 500
)

data class ValidationIssue(
    val rule: String,
    val date: String,
    val message: String
)

data class OfflineValidationReport(
    val errors: List<ValidationIssue>,
    val checkedDays: Int,
    val boundaryNote: String = "মাসের ১ম দিনের জন্য আগের মাসের শেষ দিনের তথ্য না থাকায় ১ম দিনে পূর্ববর্তী দিনের নিয়ম প্রযোজ্য হয়নি।"
) {
    val isValid: Boolean get() = errors.isEmpty()
}

sealed class OfflineGenerationOutcome {
    data class Success(
        val plan: List<OfflineDayPlan>,
        val attempts: Int,
        val nodes: Int,
        val report: OfflineValidationReport,
        val warnings: List<String>
    ) : OfflineGenerationOutcome()

    data class Failure(
        val message: String,
        val bestDepth: Int = 0,
        val totalDays: Int = 0,
        val attempts: Int = 0
    ) : OfflineGenerationOutcome()
}

fun FoodItemEntity.toOfflineFoodItem(
    categoriesById: Map<Long, FoodCategoryEntity> = emptyMap()
): OfflineFoodItem {
    val cat = categoriesById[categoryId]
    val group = when {
        foodType in listOf(
            FoodType.BREAKFAST_SHORT,
            FoodType.BREAKFAST_NORMAL,
            FoodType.BREAKFAST_LAZY,
            FoodType.BREAKFAST_SPECIAL
        ) || cat?.categoryType?.startsWith("BREAKFAST") == true -> OfflineFoodGroup.BREAKFAST
        isBhorta || foodType == FoodType.BHORTA || cat?.categoryType == CategoryType.LUNCH_SHORT -> OfflineFoodGroup.BHORTA
        foodType == FoodType.DAL || cat?.categoryType == CategoryType.LUNCH_DAL -> OfflineFoodGroup.DAL
        foodType == FoodType.SALAD || cat?.categoryType == CategoryType.LUNCH_EXTRA -> OfflineFoodGroup.SALAD
        foodType == FoodType.VEGETABLE_FRY || cat?.categoryType == CategoryType.LUNCH_VEGETABLE -> OfflineFoodGroup.FRY
        foodType == FoodType.CURRY || cat?.categoryType == CategoryType.LUNCH_CURRY -> OfflineFoodGroup.CURRY
        foodType == FoodType.MEAT || cat?.categoryType == CategoryType.LUNCH_MEAT -> OfflineFoodGroup.MEAT
        foodType == FoodType.EGG || cat?.categoryType == CategoryType.LUNCH_EGG -> OfflineFoodGroup.EGG
        foodType == FoodType.FISH || cat?.categoryType == CategoryType.LUNCH_FISH -> OfflineFoodGroup.FISH
        containsMeat -> OfflineFoodGroup.MEAT
        containsFish -> OfflineFoodGroup.FISH
        containsEgg -> OfflineFoodGroup.EGG
        isDal -> OfflineFoodGroup.DAL
        else -> OfflineFoodGroup.CURRY
    }

    val ruleType = when {
        group == OfflineFoodGroup.BHORTA -> OfflineFoodRuleType.BHORTA
        group == OfflineFoodGroup.BREAKFAST && (itemCode in BREAKFAST_OTHER_CODES || name.trim() in BREAKFAST_OTHER_NAMES) -> OfflineFoodRuleType.OTHER
        containsFish -> OfflineFoodRuleType.FISH
        containsMeat && !isSkinFry -> OfflineFoodRuleType.MEAT
        containsEgg -> OfflineFoodRuleType.EGG
        isDal && itemCode !in setOf("B03", "B14", "C14") -> OfflineFoodRuleType.DAL
        foodType == FoodType.DAL -> OfflineFoodRuleType.DAL
        else -> OfflineFoodRuleType.VEG
    }

    return OfflineFoodItem(
        id = id,
        itemCode = itemCode.ifBlank { "U$id" },
        name = name,
        group = group,
        type = ruleType,
        selected = isActive,
        canonical = canonicalDishName(name),
        isSkinFry = isSkinFry || itemCode == "F08" || name.trim() == "চামড়া ভাজি"
    )
}
