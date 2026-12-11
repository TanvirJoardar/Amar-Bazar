package com.example.meal.domain.offline

import com.example.meal.domain.MealCalendarHelper
import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random

class OfflineMealGenerator(
    private val random: Random = Random.Default,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {

    fun resolveDates(settings: OfflineMealPlanSettings): List<String> {
        return when (settings.planType) {
            OfflinePlanType.MONTH -> {
                val parts = settings.monthKey.split("-")
                val year = parts.getOrNull(0)?.toIntOrNull() ?: LocalDate.now().year
                val month = (parts.getOrNull(1)?.toIntOrNull() ?: LocalDate.now().monthValue).coerceIn(1, 12)
                val ym = YearMonth.of(year, month)
                (1..ym.lengthOfMonth()).map { day -> ym.atDay(day).toString() }
            }
            OfflinePlanType.WEEK -> {
                val parts = settings.monthKey.split("-")
                val year = parts.getOrNull(0)?.toIntOrNull() ?: LocalDate.now().year
                val month = (parts.getOrNull(1)?.toIntOrNull() ?: LocalDate.now().monthValue).coerceIn(1, 12)
                val weekRanges = MealCalendarHelper.weekRangesForMonth(month, year)
                val matchingRange = weekRanges.find { it.startDate == settings.weekStartDate }
                if (matchingRange != null) {
                    val startDay = LocalDate.parse(matchingRange.startDate).dayOfMonth
                    val endDay = LocalDate.parse(matchingRange.endDate).dayOfMonth
                    val ym = YearMonth.of(year, month)
                    (startDay..endDay).map { day -> ym.atDay(day).toString() }
                } else if (settings.weekStartDate.startsWith(settings.monthKey)) {
                    val start = runCatching { LocalDate.parse(settings.weekStartDate) }
                        .getOrElse { LocalDate.now() }
                    (0 until 7).map { offset -> start.plusDays(offset.toLong()).toString() }
                } else {
                    val start = runCatching { LocalDate.parse(settings.weekStartDate) }.getOrNull()
                    if (start != null && settings.monthKey.isBlank()) {
                        (0 until 7).map { offset -> start.plusDays(offset.toLong()).toString() }
                    } else if (weekRanges.isNotEmpty()) {
                        val firstRange = weekRanges.first()
                        val startDay = LocalDate.parse(firstRange.startDate).dayOfMonth
                        val endDay = LocalDate.parse(firstRange.endDate).dayOfMonth
                        val ym = YearMonth.of(year, month)
                        (startDay..endDay).map { day -> ym.atDay(day).toString() }
                    } else {
                        val fallbackStart = start ?: LocalDate.now()
                        (0 until 7).map { offset -> fallbackStart.plusDays(offset.toLong()).toString() }
                    }
                }
            }
            OfflinePlanType.CUSTOM -> {
                val start = runCatching { LocalDate.parse(settings.customStartDate) }
                    .getOrElse { LocalDate.now() }
                val days = settings.customDays.coerceIn(1, 90)
                (0 until days).map { offset -> start.plusDays(offset.toLong()).toString() }
            }
        }
    }

    fun generate(
        allFoods: List<OfflineFoodItem>,
        settings: OfflineMealPlanSettings,
        curryFishMapping: Map<Long, Set<Long>>? = null,
        shouldContinue: () -> Boolean = { true }
    ): OfflineGenerationOutcome {
        val dates = resolveDates(settings)
        return generateForDates(
            dates = dates,
            allFoods = allFoods,
            dalMin = settings.dalMin.coerceIn(0, 3),
            saladProb = settings.saladProb.coerceIn(0.0, 1.0),
            maxAttempts = settings.maxAttempts.coerceIn(1, 5000),
            curryFishMapping = curryFishMapping,
            shouldContinue = shouldContinue
        )
    }

    fun generateForDates(
        dates: List<String>,
        allFoods: List<OfflineFoodItem>,
        dalMin: Int,
        saladProb: Double,
        maxAttempts: Int,
        curryFishMapping: Map<Long, Set<Long>>? = null,
        shouldContinue: () -> Boolean = { true }
    ): OfflineGenerationOutcome {
        val n = dates.size
        if (n <= 0) {
            return OfflineGenerationOutcome.Failure("পরিকল্পনার জন্য কমপক্ষে ১ দিন নির্বাচন করুন।")
        }

        val pools = OfflineMealRuleEngine.makePools(allFoods, curryFishMapping)
        val requiredErrors = OfflineMealRuleEngine.validateRequired(pools, n, dalMin)
        if (requiredErrors.isNotEmpty()) {
            return OfflineGenerationOutcome.Failure(
                message = requiredErrors.joinToString("\n"),
                totalDays = n
            )
        }

        val warnings = mutableListOf<String>()
        if (!pools.bhortaOk) {
            warnings.add("ভর্তার দিন বাদ দেওয়া হয়েছে: কমপক্ষে ২টি ভর্তা, ডাল রান্না এবং ১টি নিরামিষ তরকারি Select থাকতে হবে।")
        }

        var totalNodes = 0
        var bestDepth = 0
        var tried = 0
        val startMs = clockMs()
        val timeLimitMs = 12_000L

        for (attempt in 1..maxAttempts) {
            if (!shouldContinue()) {
                return OfflineGenerationOutcome.Failure(
                    message = "প্ল্যান তৈরি বাতিল করা হয়েছে।",
                    bestDepth = bestDepth,
                    totalDays = n,
                    attempts = tried
                )
            }
            if (clockMs() - startMs > timeLimitMs) break

            tried++
            val dalDays = planDalDays(n, dalMin, pools.dal.isNotEmpty()) ?: continue

            val ctx = SearchContext(
                dates = dates,
                n = n,
                pools = pools,
                dalDays = dalDays,
                saladProb = saladProb,
                curryFishMapping = curryFishMapping,
                budget = n * 8 + 80
            )
            val ok = dfs(0, ctx, shouldContinue)
            totalNodes += ctx.nodes
            if (ctx.maxDepth > bestDepth) bestDepth = ctx.maxDepth

            if (ok) {
                val report = OfflineMealValidator.validatePlan(ctx.plan, dalMin, curryFishMapping)
                if (report.isValid) {
                    return OfflineGenerationOutcome.Success(
                        plan = ctx.plan.toList(),
                        attempts = tried,
                        nodes = totalNodes,
                        report = report,
                        warnings = warnings
                    )
                }
            }
        }

        return OfflineGenerationOutcome.Failure(
            message = "নির্দিষ্ট attempt/সময়ের মধ্যে সম্পূর্ণ Valid Plan তৈরি করা যায়নি ($tried attempt, সর্বোচ্চ $bestDepth/$n দিন পর্যন্ত)। Selected item বাড়ান, ন্যূনতম ডাল কমান অথবা attempt limit বাড়ান।\nসম্ভাব্য কারণ: খাবারের সংখ্যা কম, আগের দিনের খাবার পুনরাবৃত্তি নিষেধ, অথবা পরপর মাছ/মাংস/ডিম/ভর্তা নিষেধ।",
            bestDepth = bestDepth,
            totalDays = n,
            attempts = tried
        )
    }

    private fun planDalDays(n: Int, dalMin: Int, hasDal: Boolean): Set<Int>? {
        if (!hasDal) return emptySet()
        for (tryIdx in 0 until 40) {
            val chosen = mutableSetOf<Int>()
            var ok = true
            var w = 0
            while (w < n && ok) {
                val len = minOf(7, n - w)
                val need = OfflineMealRuleEngine.weekRequiredDalDays(len, dalMin)
                var count = 0
                val indices = (w until (w + len)).shuffled(random)
                for (k in indices) {
                    if (count >= need) break
                    if ((k - 1) !in chosen && (k + 1) !in chosen) {
                        chosen.add(k)
                        count++
                    }
                }
                if (count < need) ok = false
                w += 7
            }
            if (ok) return chosen
        }
        return null
    }

    private fun sampleNormal(
        date: String,
        pools: OfflineFoodPools,
        needDal: Boolean,
        saladProb: Double
    ): OfflineDayPlan {
        val combo = pools.combos[random.nextInt(pools.combos.size)]
        val main: List<OfflineFoodItem> = when (combo) {
            LunchCombo.MEAT -> listOf(pools.meat[random.nextInt(pools.meat.size)])
            LunchCombo.FISH -> {
                val fc = pools.fishCurry[random.nextInt(pools.fishCurry.size)]
                val chosenFish = fc.allowedFishes[random.nextInt(fc.allowedFishes.size)]
                listOf(chosenFish, fc.curry)
            }
            LunchCombo.EGG -> listOf(
                pools.eggItems[random.nextInt(pools.eggItems.size)],
                pools.vegCurry[random.nextInt(pools.vegCurry.size)]
            )
        }
        val saladItem = if (pools.salad.isNotEmpty() && random.nextDouble() < saladProb) {
            pools.salad[random.nextInt(pools.salad.size)]
        } else {
            null
        }
        return OfflineDayPlan(
            date = date,
            kind = DayKind.NORMAL,
            breakfast = pools.breakfast[random.nextInt(pools.breakfast.size)],
            lunch = OfflineLunch(
                fry = pools.fry[random.nextInt(pools.fry.size)],
                main = main,
                bhortas = emptyList(),
                dal = if (needDal) pools.dal[random.nextInt(pools.dal.size)] else null,
                salad = saladItem
            ),
            dinner = null
        )
    }

    private fun sampleBhorta(date: String, pools: OfflineFoodPools): OfflineDayPlan {
        val bhortaPair = pools.bhorta.shuffled(random).take(2)
        return OfflineDayPlan(
            date = date,
            kind = DayKind.BHORTA,
            breakfast = pools.breakfast[random.nextInt(pools.breakfast.size)],
            lunch = OfflineLunch(
                fry = null,
                main = emptyList(),
                bhortas = bhortaPair,
                dal = pools.dal[random.nextInt(pools.dal.size)],
                salad = null
            ),
            dinner = pools.vegCurry[random.nextInt(pools.vegCurry.size)]
        )
    }

    private fun candidatesFor(dayIdx: Int, ctx: SearchContext): List<OfflineDayPlan> {
        val pools = ctx.pools
        val prev = ctx.plan.getOrNull(dayIdx - 1)
        val dd = ctx.dalDays
        val bhortaAllowed = pools.bhortaOk &&
            (prev == null || prev.kind != DayKind.BHORTA) &&
            (dayIdx in dd || ((dayIdx - 1) !in dd && (dayIdx + 1) !in dd))

        val out = mutableListOf<OfflineDayPlan>()
        val seenKeys = HashSet<String>()
        var tries = 0
        while (out.size < 15 && tries < 1500) {
            tries++
            val candidate = if (bhortaAllowed && random.nextDouble() < 0.2) {
                sampleBhorta(ctx.dates[dayIdx], pools)
            } else {
                sampleNormal(ctx.dates[dayIdx], pools, dayIdx in dd, ctx.saladProb)
            }
            val key = candidate.kind.name + "|" + OfflineMealRuleEngine.allIdsOf(candidate).joinToString("|")
            if (!seenKeys.add(key)) continue
            if (OfflineMealRuleEngine.sameDayValid(candidate, ctx.curryFishMapping) &&
                OfflineMealRuleEngine.previousDayValid(candidate, prev)
            ) {
                out.add(candidate)
            }
        }
        return out
            .map { day ->
                val usageSum = OfflineMealRuleEngine.allIdsOf(day).sumOf { id -> ctx.usage[id] ?: 0 }
                day to (usageSum + random.nextDouble() * 2.0)
            }
            .sortedBy { it.second }
            .map { it.first }
    }

    private fun bumpUsage(day: OfflineDayPlan, delta: Int, usage: MutableMap<Long, Int>) {
        for (id in OfflineMealRuleEngine.allIdsOf(day)) {
            usage[id] = (usage[id] ?: 0) + delta
        }
    }

    private fun dfs(i: Int, ctx: SearchContext, shouldContinue: () -> Boolean): Boolean {
        if (i > ctx.maxDepth) ctx.maxDepth = i
        if (i == ctx.n) return true
        if (!shouldContinue()) {
            ctx.aborted = true
            return false
        }
        ctx.nodes++
        if (ctx.nodes > ctx.budget) {
            ctx.aborted = true
            return false
        }
        val candidates = candidatesFor(i, ctx)
        for (cand in candidates) {
            ctx.plan.add(cand)
            bumpUsage(cand, 1, ctx.usage)
            if (dfs(i + 1, ctx, shouldContinue)) return true
            ctx.plan.removeAt(ctx.plan.lastIndex)
            bumpUsage(cand, -1, ctx.usage)
            if (ctx.aborted) return false
        }
        return false
    }

    private class SearchContext(
        val dates: List<String>,
        val n: Int,
        val pools: OfflineFoodPools,
        val dalDays: Set<Int>,
        val saladProb: Double,
        val curryFishMapping: Map<Long, Set<Long>>?,
        val budget: Int
    ) {
        val plan = mutableListOf<OfflineDayPlan>()
        val usage = mutableMapOf<Long, Int>()
        var nodes: Int = 0
        var maxDepth: Int = 0
        var aborted: Boolean = false
    }
}
