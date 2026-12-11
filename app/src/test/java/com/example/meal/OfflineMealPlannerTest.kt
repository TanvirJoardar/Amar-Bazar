package com.example.meal

import com.example.meal.domain.MealCalendarHelper
import com.example.meal.domain.offline.DayKind
import com.example.meal.domain.offline.LunchCombo
import com.example.meal.domain.offline.OfflineDayPlan
import com.example.meal.domain.offline.OfflineFoodGroup
import com.example.meal.domain.offline.OfflineFoodItem
import com.example.meal.domain.offline.OfflineFoodRuleType
import com.example.meal.domain.offline.OfflineGenerationOutcome
import com.example.meal.domain.offline.OfflineLunch
import com.example.meal.domain.offline.OfflineMealGenerator
import com.example.meal.domain.offline.OfflineMealPlanSettings
import com.example.meal.domain.offline.OfflineMealRuleEngine
import com.example.meal.domain.offline.OfflineMealValidator
import com.example.meal.domain.offline.OfflinePlanType
import com.example.meal.domain.offline.canonicalDishName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class OfflineMealPlannerTest {

    @Test
    fun `canonicalDishName strips Bangla cooking words and matches equivalents`() {
        assertEquals(canonicalDishName("শিম ভাজি"), canonicalDishName("শিম"))
        assertEquals(canonicalDishName("ডিম ভাজি"), canonicalDishName("ডিম"))
        assertEquals(canonicalDishName("পটল ভাজি"), canonicalDishName("পটল"))
        assertEquals(canonicalDishName("মিষ্টি কুমড়া ভাজি"), canonicalDishName("মিষ্টি কুমড়া"))
        assertEquals(canonicalDishName("পালং শাক রান্না"), canonicalDishName("পালং শাক"))
    }

    @Test
    fun `full 85 item catalog generates valid 31-day plan 100 times across random seeds`() {
        val allFoods = seedAll85OfflineFoods()
        assertEquals(85, allFoods.size)

        for (seed in 1..100) {
            val generator = OfflineMealGenerator(random = Random(seed))
            val settings = OfflineMealPlanSettings(
                planType = OfflinePlanType.MONTH,
                monthKey = "2026-12",
                weekStartDate = "2026-12-01",
                customStartDate = "2026-12-01",
                customDays = 31,
                dalMin = 2,
                saladProb = 0.4,
                maxAttempts = 500
            )
            val outcome = generator.generate(allFoods, settings)
            assertTrue("Seed $seed failed: $outcome", outcome is OfflineGenerationOutcome.Success)
            val success = outcome as OfflineGenerationOutcome.Success
            assertEquals(31, success.plan.size)

            val report = OfflineMealValidator.validatePlan(success.plan, dalMin = 2)
            assertTrue(
                "Seed $seed validation errors: ${report.errors.joinToString { it.message }}",
                report.isValid
            )

            success.plan.forEach { day ->
                if (day.kind == DayKind.NORMAL) {
                    assertNotNull(day.lunch.fry)
                    assertNotNull(OfflineMealRuleEngine.comboOf(day))
                    assertNull(day.dinner)
                } else {
                    assertEquals(2, day.lunch.bhortas.size)
                    assertNotNull(day.lunch.dal)
                    assertNotNull(day.dinner)
                    assertEquals(OfflineFoodRuleType.VEG, day.dinner?.type)
                }
            }
        }
    }

    @Test
    fun `no consecutive duplicates, no consecutive protein or bhorta days, and BH07 is not fish`() {
        val allFoods = seedAll85OfflineFoods()
        val bhorta7 = allFoods.first { it.itemCode == "BH07" }
        assertEquals(OfflineFoodRuleType.BHORTA, bhorta7.type)
        assertEquals(OfflineFoodGroup.BHORTA, bhorta7.group)

        // BH07 alone on a bhorta day does not classify the day as a Fish Day
        val sampleBhortaDay = OfflineDayPlan(
            date = "2026-12-01",
            kind = DayKind.BHORTA,
            breakfast = allFoods.first { it.itemCode == "B04" },
            lunch = OfflineLunch(
                bhortas = listOf(allFoods.first { it.itemCode == "BH01" }, bhorta7),
                dal = allFoods.first { it.itemCode == "D01" }
            ),
            dinner = allFoods.first { it.itemCode == "C02" }
        )
        assertFalse(OfflineMealRuleEngine.isFishDay(sampleBhortaDay))
        assertTrue(OfflineMealRuleEngine.isBhortaDay(sampleBhortaDay))

        // Next day having fish after a BH07 bhorta day is completely valid
        val fishNextDay = OfflineDayPlan(
            date = "2026-12-02",
            kind = DayKind.NORMAL,
            breakfast = allFoods.first { it.itemCode == "B05" },
            lunch = OfflineLunch(
                fry = allFoods.first { it.itemCode == "F03" },
                main = listOf(
                    allFoods.first { it.itemCode == "FI02" },
                    allFoods.first { it.itemCode == "C01" }
                )
            )
        )
        assertTrue(OfflineMealRuleEngine.previousDayValid(fishNextDay, sampleBhortaDay))

        // Check generated 31-day plan obeys all adjacency rules
        val generator = OfflineMealGenerator(random = Random(42))
        val outcome = generator.generateForDates(
            dates = (1..31).map { String.format("2026-12-%02d", it) },
            allFoods = allFoods,
            dalMin = 2,
            saladProb = 0.5,
            maxAttempts = 500
        ) as OfflineGenerationOutcome.Success

        val plan = outcome.plan
        for (i in 1 until plan.size) {
            val prev = plan[i - 1]
            val curr = plan[i]
            assertTrue("Adjacent rule violated at ${curr.date}", OfflineMealRuleEngine.previousDayValid(curr, prev))
            assertFalse(OfflineMealRuleEngine.isFishDay(curr) && OfflineMealRuleEngine.isFishDay(prev))
            assertFalse(OfflineMealRuleEngine.isMeatDay(curr) && OfflineMealRuleEngine.isMeatDay(prev))
            assertFalse(OfflineMealRuleEngine.isEggDay(curr) && OfflineMealRuleEngine.isEggDay(prev))
            assertFalse(OfflineMealRuleEngine.isBhortaDay(curr) && OfflineMealRuleEngine.isBhortaDay(prev))
        }
    }

    @Test
    fun `F08 skin fry is forbidden on meat days but allowed on fish or egg days and does not trigger meat day`() {
        val allFoods = seedAll85OfflineFoods()
        val f08 = allFoods.first { it.itemCode == "F08" }
        assertTrue(f08.isSkinFry)
        assertEquals(OfflineFoodRuleType.VEG, f08.type)

        val invalidMeatDay = OfflineDayPlan(
            date = "2026-12-03",
            kind = DayKind.NORMAL,
            breakfast = allFoods.first { it.itemCode == "B05" },
            lunch = OfflineLunch(
                fry = f08,
                main = listOf(allFoods.first { it.itemCode == "M01" })
            )
        )
        assertFalse(OfflineMealRuleEngine.sameDayValid(invalidMeatDay))
        val rep = OfflineMealValidator.validatePlan(listOf(invalidMeatDay), dalMin = 0)
        assertFalse(rep.isValid)
        assertTrue(rep.errors.any { it.rule.contains("5.5") })

        val validEggWithF08 = OfflineDayPlan(
            date = "2026-12-03",
            kind = DayKind.NORMAL,
            breakfast = allFoods.first { it.itemCode == "B05" },
            lunch = OfflineLunch(
                fry = f08,
                main = listOf(
                    allFoods.first { it.itemCode == "M09" },
                    allFoods.first { it.itemCode == "C02" }
                )
            )
        )
        assertFalse(OfflineMealRuleEngine.isMeatDay(validEggWithF08))
        assertTrue(OfflineMealRuleEngine.sameDayValid(validEggWithF08))

        // Force F08 as the ONLY selected fry along with meat + fish -> Meat day must never pick F08, only Fish/Egg days can exist
        val allFoodsCopy = allFoods
        for (seed in 1..20) {
            val res = OfflineMealGenerator(Random(seed)).generateForDates(
                dates = (1..30).map { String.format("2026-11-%02d", it) },
                allFoods = allFoodsCopy,
                dalMin = 2,
                saladProb = 0.4,
                maxAttempts = 500
            ) as OfflineGenerationOutcome.Success
            res.plan.forEach { day ->
                if (OfflineMealRuleEngine.isMeatDay(day)) {
                    assertFalse("Meat day paired with F08 on ${day.date}", day.lunch.fry?.itemCode == "F08")
                }
            }
        }
    }

    @Test
    fun `weekly dal quota satisfies every 7-day chunk and proportional last chunk for dalMin 0 to 3`() {
        val allFoods = seedAll85OfflineFoods()
        val dates = (1..31).map { String.format("2026-12-%02d", it) }

        for (dalMin in 0..3) {
            val outcome = OfflineMealGenerator(Random(100 + dalMin)).generateForDates(
                dates = dates,
                allFoods = allFoods,
                dalMin = dalMin,
                saladProb = 0.4,
                maxAttempts = 500
            )
            assertTrue("dalMin=$dalMin failed: $outcome", outcome is OfflineGenerationOutcome.Success)
            val plan = (outcome as OfflineGenerationOutcome.Success).plan
            plan.chunked(7).forEach { chunk ->
                val expectedMin = OfflineMealRuleEngine.weekRequiredDalDays(chunk.size, dalMin)
                val actual = chunk.count { it.lunch.dal != null }
                assertTrue("Chunk size=${chunk.size}, dalMin=$dalMin expected >=$expectedMin got $actual", actual >= expectedMin)
            }
            assertTrue(OfflineMealValidator.validatePlan(plan, dalMin).isValid)
        }
    }

    @Test
    fun `curry fish mapping restricts fish pairing strictly to configured fishes`() {
        val allFoods = seedAll85OfflineFoods()
        val c01 = allFoods.first { it.itemCode == "C01" }
        val c02 = allFoods.first { it.itemCode == "C02" }
        val fi13 = allFoods.first { it.itemCode == "FI13" }
        val fi02 = allFoods.first { it.itemCode == "FI02" }
        val fi03 = allFoods.first { it.itemCode == "FI03" }

        val allowedForC01 = setOf(fi13.id, fi02.id)
        val mapping: MutableMap<Long, Set<Long>> = allFoods
            .filter { it.group == OfflineFoodGroup.CURRY }
            .associate { it.id to emptySet<Long>() }
            .toMutableMap()
        mapping[c01.id] = allowedForC01
        mapping[c02.id] = emptySet()

        // Direct validator rejection check for unmapped pairing
        val invalidFishDay = OfflineDayPlan(
            date = "2026-12-01",
            kind = DayKind.NORMAL,
            breakfast = allFoods.first { it.itemCode == "B05" },
            lunch = OfflineLunch(
                fry = allFoods.first { it.itemCode == "F03" },
                main = listOf(fi03, c01)
            )
        )
        assertFalse(OfflineMealRuleEngine.sameDayValid(invalidFishDay, mapping))
        val badReport = OfflineMealValidator.validatePlan(listOf(invalidFishDay), dalMin = 0, curryFishMapping = mapping)
        assertFalse(badReport.isValid)
        assertTrue(badReport.errors.any { it.rule.contains("5.6") })

        // 40 generated plans: every fish day must pair C01 with only FI13/FI02, and C02 never on any fish day
        var totalFishDays = 0
        for (seed in 1..40) {
            val out = OfflineMealGenerator(Random(seed)).generateForDates(
                dates = (1..21).map { String.format("2026-08-%02d", it) },
                allFoods = allFoods,
                dalMin = 1,
                saladProb = 0.2,
                maxAttempts = 500,
                curryFishMapping = mapping
            ) as OfflineGenerationOutcome.Success

            out.plan.forEach { day ->
                if (OfflineMealRuleEngine.comboOf(day) == LunchCombo.FISH) {
                    totalFishDays++
                    val fish = day.lunch.main[0]
                    val curry = day.lunch.main[1]
                    assertEquals(c01.id, curry.id)
                    assertTrue(fish.id in allowedForC01)
                }
            }
        }
        assertTrue("Expected at least some fish days across 40 runs", totalFishDays > 0)
    }

    @Test
    fun `C14 C15 C20 never appear in egg combo or bhorta dinner and validator catches violations`() {
        val allFoods = seedAll85OfflineFoods()
        val forbiddenCodes = setOf("C14", "C15", "C20")
        val egg = allFoods.first { it.itemCode == "M09" }

        forbiddenCodes.forEach { code ->
            val badCurry = allFoods.first { it.itemCode == code }
            // Verify cannot be egg combo
            val badEggDay = OfflineDayPlan(
                date = "2026-12-01",
                kind = DayKind.NORMAL,
                breakfast = allFoods.first { it.itemCode == "B05" },
                lunch = OfflineLunch(
                    fry = allFoods.first { it.itemCode == "F03" },
                    main = listOf(egg, badCurry)
                )
            )
            assertFalse("$code must not be valid in egg combo", OfflineMealRuleEngine.sameDayValid(badEggDay))
            assertFalse(OfflineMealValidator.validatePlan(listOf(badEggDay), 0).isValid)

            // Verify cannot be bhorta dinner
            val badBhortaDinner = OfflineDayPlan(
                date = "2026-12-02",
                kind = DayKind.BHORTA,
                breakfast = allFoods.first { it.itemCode == "B05" },
                lunch = OfflineLunch(
                    bhortas = listOf(
                        allFoods.first { it.itemCode == "BH01" },
                        allFoods.first { it.itemCode == "BH02" }
                    ),
                    dal = allFoods.first { it.itemCode == "D01" }
                ),
                dinner = badCurry
            )
            assertFalse("$code must not be valid as bhorta dinner", OfflineMealRuleEngine.sameDayValid(badBhortaDinner))
            assertFalse(OfflineMealValidator.validatePlan(listOf(badBhortaDinner), 0).isValid)
        }

        // Verify across 30 generated plans
        for (seed in 1..30) {
            val res = OfflineMealGenerator(Random(seed)).generateForDates(
                dates = (1..30).map { String.format("2026-09-%02d", it) },
                allFoods = allFoods,
                dalMin = 2,
                saladProb = 0.4,
                maxAttempts = 500
            ) as OfflineGenerationOutcome.Success
            res.plan.forEach { day ->
                if (OfflineMealRuleEngine.comboOf(day) == LunchCombo.EGG) {
                    assertFalse(day.lunch.main[1].itemCode in forbiddenCodes)
                }
                if (day.kind == DayKind.BHORTA) {
                    assertFalse(day.dinner?.itemCode in forbiddenCodes)
                }
            }
        }
    }

    @Test
    fun `all curry fish mappings empty generates valid plan without fish days`() {
        val allFoods = seedAll85OfflineFoods()
        val emptyMapping = allFoods
            .filter { it.group == OfflineFoodGroup.CURRY }
            .associate { it.id to emptySet<Long>() }

        val res = OfflineMealGenerator(Random(7)).generateForDates(
            dates = (1..21).map { String.format("2026-07-%02d", it) },
            allFoods = allFoods,
            dalMin = 2,
            saladProb = 0.4,
            maxAttempts = 500,
            curryFishMapping = emptyMapping
        )
        assertTrue("Expected success even with empty fish mappings: $res", res is OfflineGenerationOutcome.Success)
        val success = res as OfflineGenerationOutcome.Success
        assertTrue(success.plan.none { OfflineMealRuleEngine.isFishDay(it) })
        assertTrue(OfflineMealValidator.validatePlan(success.plan, 2, emptyMapping).isValid)
    }

    @Test
    fun `minimal selection generates valid 14-day plan`() {
        val keepCodes = setOf("B01", "B02", "B03", "F01", "F02", "M01", "FI02", "C01", "C02", "D01", "S01")
        val foods = seedAll85OfflineFoods().map {
            it.copy(selected = it.itemCode in keepCodes)
        }

        val outcome = OfflineMealGenerator(Random(11)).generateForDates(
            dates = (1..14).map { String.format("2026-05-%02d", it) },
            allFoods = foods,
            dalMin = 2,
            saladProb = 0.4,
            maxAttempts = 500
        )
        assertTrue("Minimal selection failed: $outcome", outcome is OfflineGenerationOutcome.Success)
        val success = outcome as OfflineGenerationOutcome.Success
        assertEquals(14, success.plan.size)
        assertTrue(OfflineMealValidator.validatePlan(success.plan, 2).isValid)
    }

    @Test
    fun `edge cases handle missing veg curry warning and missing combos error`() {
        // 1. No VEG curry (only C14, C15 egg curries and C20 fish curry) -> bhorta days skipped with warning, plan still generates using MEAT + FISH
        val noVegCurryFoods = seedAll85OfflineFoods().map {
            if (it.group == OfflineFoodGroup.CURRY && it.type == OfflineFoodRuleType.VEG) {
                it.copy(selected = false)
            } else {
                it
            }
        }
        val bhortaSkippedOutcome = OfflineMealGenerator(Random(3)).generateForDates(
            dates = (1..14).map { String.format("2026-06-%02d", it) },
            allFoods = noVegCurryFoods,
            dalMin = 2,
            saladProb = 0.3,
            maxAttempts = 500
        )
        assertTrue(bhortaSkippedOutcome is OfflineGenerationOutcome.Success)
        val success = bhortaSkippedOutcome as OfflineGenerationOutcome.Success
        assertTrue(success.warnings.any { it.contains("ভর্তার দিন বাদ দেওয়া হয়েছে") })
        assertTrue(success.plan.none { it.kind == DayKind.BHORTA })

        // 2. No meat, no fish, no egg -> explicit error
        val noComboFoods = seedAll85OfflineFoods().map {
            if (it.group in setOf(OfflineFoodGroup.MEAT, OfflineFoodGroup.FISH, OfflineFoodGroup.EGG)) {
                it.copy(selected = false)
            } else {
                it
            }
        }
        val noComboOutcome = OfflineMealGenerator(Random(3)).generateForDates(
            dates = (1..7).map { String.format("2026-06-%02d", it) },
            allFoods = noComboFoods,
            dalMin = 1,
            saladProb = 0.3,
            maxAttempts = 200
        )
        assertTrue(noComboOutcome is OfflineGenerationOutcome.Failure)
        val failure = noComboOutcome as OfflineGenerationOutcome.Failure
        assertTrue(failure.message.contains("দুপুরের জন্য অন্তত একটি কম্বিনেশন দরকার"))
    }

    @Test
    fun `plan types resolve correct day counts including leap and non-leap February`() {
        val generator = OfflineMealGenerator()

        // Month: Feb 2025 (28 days), Feb 2024 (29 days), Dec 2026 (31 days)
        val feb25 = generator.resolveDates(
            OfflineMealPlanSettings(OfflinePlanType.MONTH, "2025-02", "2025-02-01", "2025-02-01")
        )
        assertEquals(28, feb25.size)
        assertEquals("2025-02-28", feb25.last())

        val feb24 = generator.resolveDates(
            OfflineMealPlanSettings(OfflinePlanType.MONTH, "2024-02", "2024-02-01", "2024-02-01")
        )
        assertEquals(29, feb24.size)
        assertEquals("2024-02-29", feb24.last())

        val dec26 = generator.resolveDates(
            OfflineMealPlanSettings(OfflinePlanType.MONTH, "2026-12", "2026-12-01", "2026-12-01")
        )
        assertEquals(31, dec26.size)

        // Week: 7 days
        val weekDates = generator.resolveDates(
            OfflineMealPlanSettings(OfflinePlanType.WEEK, "2026-12", "2026-12-10", "2026-12-10")
        )
        assertEquals(7, weekDates.size)
        assertEquals("2026-12-10", weekDates.first())
        assertEquals("2026-12-16", weekDates.last())

        // Custom: clamped 1..90
        val customDates = generator.resolveDates(
            OfflineMealPlanSettings(OfflinePlanType.CUSTOM, "2026-12", "2026-12-01", "2026-12-05", customDays = 45)
        )
        assertEquals(45, customDates.size)
        assertEquals("2026-12-05", customDates.first())
    }

    @Test
    fun `cancellation callback stops generator cleanly`() {
        val allFoods = seedAll85OfflineFoods()
        var checks = 0
        val outcome = OfflineMealGenerator(Random(9)).generateForDates(
            dates = (1..31).map { String.format("2026-12-%02d", it) },
            allFoods = allFoods,
            dalMin = 2,
            saladProb = 0.4,
            maxAttempts = 500,
            shouldContinue = {
                checks++
                checks < 3
            }
        )
        assertTrue(outcome is OfflineGenerationOutcome.Failure)
        assertEquals("প্ল্যান তৈরি বাতিল করা হয়েছে।", (outcome as OfflineGenerationOutcome.Failure).message)
    }

    @Test
    fun `calendar helper defaults weekly section to today when viewing current month or plan`() {
        assertEquals(1, MealCalendarHelper.defaultWeekForMonth(12, 2026, LocalDate.of(2026, 12, 5)))
        assertEquals(2, MealCalendarHelper.defaultWeekForMonth(12, 2026, LocalDate.of(2026, 12, 10)))
        assertEquals(3, MealCalendarHelper.defaultWeekForMonth(12, 2026, LocalDate.of(2026, 12, 18)))
        assertEquals(4, MealCalendarHelper.defaultWeekForMonth(12, 2026, LocalDate.of(2026, 12, 25)))
        assertEquals(5, MealCalendarHelper.defaultWeekForMonth(12, 2026, LocalDate.of(2026, 12, 30)))
        assertEquals(1, MealCalendarHelper.defaultWeekForMonth(11, 2026, LocalDate.of(2026, 12, 30)))

        val decDates = MealCalendarHelper.allDatesInMonth(12, 2026)
        assertEquals(3, MealCalendarHelper.defaultWeekForDates(decDates, LocalDate.of(2026, 12, 16)))
        assertEquals(1, MealCalendarHelper.defaultWeekForDates(decDates, LocalDate.of(2027, 1, 2)))
    }

    @Test
    fun `weekly offline planner divides month into 7-day sections and generates plan for selected week`() {
        val generator = OfflineMealGenerator(random = Random(42))
        val monthRanges = MealCalendarHelper.weekRangesForMonth(12, 2026)
        assertEquals(5, monthRanges.size)

        // Week 1: 1-7
        val w1Dates = generator.resolveDates(
            OfflineMealPlanSettings(OfflinePlanType.WEEK, "2026-12", monthRanges[0].startDate, "")
        )
        assertEquals(7, w1Dates.size)
        assertEquals("2026-12-01", w1Dates.first())
        assertEquals("2026-12-07", w1Dates.last())

        // Week 2: 8-14
        val w2Dates = generator.resolveDates(
            OfflineMealPlanSettings(OfflinePlanType.WEEK, "2026-12", monthRanges[1].startDate, "")
        )
        assertEquals(7, w2Dates.size)
        assertEquals("2026-12-08", w2Dates.first())
        assertEquals("2026-12-14", w2Dates.last())

        // Week 5: 29-31
        val w5Dates = generator.resolveDates(
            OfflineMealPlanSettings(OfflinePlanType.WEEK, "2026-12", monthRanges[4].startDate, "")
        )
        assertEquals(3, w5Dates.size)
        assertEquals("2026-12-29", w5Dates.first())
        assertEquals("2026-12-31", w5Dates.last())

        // Dropdown labels formatting
        val labels = monthRanges.map { com.example.meal.ui.formatOfflineWeekDropdownLabel(it) }
        assertEquals("১ম সপ্তাহ (১-৭ তারিখ)", labels[0])
        assertEquals("২য় সপ্তাহ (৮-১৪ তারিখ)", labels[1])
        assertEquals("৩য় সপ্তাহ (১৫-২১ তারিখ)", labels[2])
        assertEquals("৪র্থ সপ্তাহ (২২-২৮ তারিখ)", labels[3])
        assertEquals("৫ম সপ্তাহ (২৯-৩১ তারিখ)", labels[4])
    }

    companion object {
        fun seedAll85OfflineFoods(): List<OfflineFoodItem> {
            var nextId = 1L
            fun item(
                code: String,
                name: String,
                group: OfflineFoodGroup,
                type: OfflineFoodRuleType,
                isSkinFry: Boolean = false
            ) = OfflineFoodItem(
                id = nextId++,
                itemCode = code,
                name = name,
                group = group,
                type = type,
                selected = true,
                isSkinFry = isSkinFry
            )

            return listOf(
                // Breakfast (19)
                item("B01", "ডিম ভাজি", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.EGG),
                item("B02", "দুধ দিয়ে রুটি", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.OTHER),
                item("B03", "হোটেল থেকে ডাল ভাজি", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.OTHER),
                item("B04", "ধাপড়া", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.OTHER),
                item("B05", "সেমাই", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.OTHER),
                item("B06", "সুজি", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.OTHER),
                item("B07", "কলা ঘণ্টো", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.VEG),
                item("B08", "আলু ঘণ্টো", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.VEG),
                item("B09", "আলু ভাজি", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.VEG),
                item("B10", "ধুন্দল ভাজি", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.VEG),
                item("B11", "ঢেঁড়স ভাজি", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.VEG),
                item("B12", "বরবটি আলু ভাজি", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.VEG),
                item("B13", "শিম আলু ভাজি", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.VEG),
                item("B14", "ডাল দিয়ে পালং শাক", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.VEG),
                item("B15", "পেঁপে ভাজি", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.VEG),
                item("B16", "বুটের ডাল", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.DAL),
                item("B17", "রাতের তরকারি", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.OTHER),
                item("B18", "ডিম দিয়ে ভাত ভাজি", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.EGG),
                item("B19", "আলু পরোটা", OfflineFoodGroup.BREAKFAST, OfflineFoodRuleType.VEG),

                // Bhorta (7)
                item("BH01", "আলু ভর্তা", OfflineFoodGroup.BHORTA, OfflineFoodRuleType.BHORTA),
                item("BH02", "বেগুন ভর্তা", OfflineFoodGroup.BHORTA, OfflineFoodRuleType.BHORTA),
                item("BH03", "ডাল ভর্তা", OfflineFoodGroup.BHORTA, OfflineFoodRuleType.BHORTA),
                item("BH04", "পেঁপে ভর্তা", OfflineFoodGroup.BHORTA, OfflineFoodRuleType.BHORTA),
                item("BH05", "শিম ভর্তা", OfflineFoodGroup.BHORTA, OfflineFoodRuleType.BHORTA),
                item("BH06", "ওল ভর্তা", OfflineFoodGroup.BHORTA, OfflineFoodRuleType.BHORTA),
                item("BH07", "মাছ ভর্তা", OfflineFoodGroup.BHORTA, OfflineFoodRuleType.BHORTA),

                // Fry (13)
                item("F01", "বরবটি", OfflineFoodGroup.FRY, OfflineFoodRuleType.VEG),
                item("F02", "শিম", OfflineFoodGroup.FRY, OfflineFoodRuleType.VEG),
                item("F03", "লালশাক", OfflineFoodGroup.FRY, OfflineFoodRuleType.VEG),
                item("F04", "সবুজ শাক", OfflineFoodGroup.FRY, OfflineFoodRuleType.VEG),
                item("F05", "পালং শাক", OfflineFoodGroup.FRY, OfflineFoodRuleType.VEG),
                item("F06", "ভেন্ডি", OfflineFoodGroup.FRY, OfflineFoodRuleType.VEG),
                item("F07", "পাতাকপি", OfflineFoodGroup.FRY, OfflineFoodRuleType.VEG),
                item("F08", "চামড়া ভাজি", OfflineFoodGroup.FRY, OfflineFoodRuleType.VEG, isSkinFry = true),
                item("F09", "পটল ভাজি", OfflineFoodGroup.FRY, OfflineFoodRuleType.VEG),
                item("F10", "মিষ্টি কুমড়া ভাজি", OfflineFoodGroup.FRY, OfflineFoodRuleType.VEG),
                item("F11", "কচুর পাতা ঘণ্ট", OfflineFoodGroup.FRY, OfflineFoodRuleType.VEG),
                item("F12", "পাতাকপি-ডাল ভাজি", OfflineFoodGroup.FRY, OfflineFoodRuleType.VEG),
                item("F13", "ফুলকপি-আলু ভাজি", OfflineFoodGroup.FRY, OfflineFoodRuleType.VEG),

                // Curry (20)
                item("C01", "ফুলকপি", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C02", "লাউ", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C03", "বেগুন", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C04", "মিচুড়ি", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C05", "পটল", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C06", "মিষ্টি কুমড়া", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C07", "টমেটো", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C08", "কচুর লতি", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C09", "কচুর মুখি", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C10", "ওল", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C11", "পুঁইশাক", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C12", "মিষ্টি কুমড়ার শাক", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C13", "কাঁচা কলা", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C14", "ডিম ডাল", OfflineFoodGroup.CURRY, OfflineFoodRuleType.EGG),
                item("C15", "ডিম আলু", OfflineFoodGroup.CURRY, OfflineFoodRuleType.EGG),
                item("C16", "পালং শাক", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C17", "মেটে আলু", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C18", "শিম", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C19", "মুলা-বেগুন", OfflineFoodGroup.CURRY, OfflineFoodRuleType.VEG),
                item("C20", "মুড়ো ঘণ্টো", OfflineFoodGroup.CURRY, OfflineFoodRuleType.FISH),

                // Meat (9)
                item("M01", "গরুর মাংস", OfflineFoodGroup.MEAT, OfflineFoodRuleType.MEAT),
                item("M02", "গরুর কলিজা", OfflineFoodGroup.MEAT, OfflineFoodRuleType.MEAT),
                item("M03", "গরুর ফেফসা", OfflineFoodGroup.MEAT, OfflineFoodRuleType.MEAT),
                item("M04", "গরুর মগজ", OfflineFoodGroup.MEAT, OfflineFoodRuleType.MEAT),
                item("M05", "খাসির পা", OfflineFoodGroup.MEAT, OfflineFoodRuleType.MEAT),
                item("M06", "ভুঁড়ি", OfflineFoodGroup.MEAT, OfflineFoodRuleType.MEAT),
                item("M07", "ব্রয়লার মুরগি", OfflineFoodGroup.MEAT, OfflineFoodRuleType.MEAT),
                item("M08", "সোনালী মুরগি", OfflineFoodGroup.MEAT, OfflineFoodRuleType.MEAT),
                item("M10", "হাঁস", OfflineFoodGroup.MEAT, OfflineFoodRuleType.MEAT),

                // Egg (1)
                item("M09", "ডিম", OfflineFoodGroup.EGG, OfflineFoodRuleType.EGG),

                // Fish (12)
                item("FI02", "রুই", OfflineFoodGroup.FISH, OfflineFoodRuleType.FISH),
                item("FI03", "তেলাপিয়া", OfflineFoodGroup.FISH, OfflineFoodRuleType.FISH),
                item("FI04", "টাকি", OfflineFoodGroup.FISH, OfflineFoodRuleType.FISH),
                item("FI05", "চিংড়ি", OfflineFoodGroup.FISH, OfflineFoodRuleType.FISH),
                item("FI06", "পাবদা", OfflineFoodGroup.FISH, OfflineFoodRuleType.FISH),
                item("FI07", "পুটি", OfflineFoodGroup.FISH, OfflineFoodRuleType.FISH),
                item("FI08", "বাটা", OfflineFoodGroup.FISH, OfflineFoodRuleType.FISH),
                item("FI09", "বেলে", OfflineFoodGroup.FISH, OfflineFoodRuleType.FISH),
                item("FI10", "টেংরা", OfflineFoodGroup.FISH, OfflineFoodRuleType.FISH),
                item("FI11", "পাকাল", OfflineFoodGroup.FISH, OfflineFoodRuleType.FISH),
                item("FI12", "জিয়েল", OfflineFoodGroup.FISH, OfflineFoodRuleType.FISH),
                item("FI13", "ইলিশ", OfflineFoodGroup.FISH, OfflineFoodRuleType.FISH),

                // Salad (3)
                item("S01", "শসা", OfflineFoodGroup.SALAD, OfflineFoodRuleType.VEG),
                item("S02", "গাজর", OfflineFoodGroup.SALAD, OfflineFoodRuleType.VEG),
                item("S03", "লেবু", OfflineFoodGroup.SALAD, OfflineFoodRuleType.VEG),

                // Dal (1)
                item("D01", "ডাল রান্না", OfflineFoodGroup.DAL, OfflineFoodRuleType.DAL)
            )
        }
    }
}
