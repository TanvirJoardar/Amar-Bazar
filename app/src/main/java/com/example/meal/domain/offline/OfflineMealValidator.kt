package com.example.meal.domain.offline

object OfflineMealValidator {

    fun validatePlan(
        plan: List<OfflineDayPlan>,
        dalMin: Int,
        curryFishMapping: Map<Long, Set<Long>>? = null
    ): OfflineValidationReport {
        val errors = mutableListOf<ValidationIssue>()

        for (i in plan.indices) {
            val day = plan[i]
            val prev = if (i > 0) plan[i - 1] else null

            validateSingleDay(
                day = day,
                prev = prev,
                curryFishMapping = curryFishMapping,
                errors = errors
            )
        }

        // 5.8 Weekly dal quota (each 7-day chunk starting from day 1)
        var weekIdx = 0
        var start = 0
        while (start < plan.size) {
            val end = minOf(start + 7, plan.size)
            val chunk = plan.subList(start, end)
            val required = OfflineMealRuleEngine.weekRequiredDalDays(chunk.size, dalMin)
            val actual = chunk.count { it.lunch.dal != null }
            if (actual < required) {
                errors.add(
                    ValidationIssue(
                        rule = "5.8 ডাল কোটা",
                        date = "${chunk.first().date} – ${chunk.last().date}",
                        message = "সপ্তাহ ${weekIdx + 1}: ডাল $actual দিন (ন্যূনতম $required দিন দরকার)"
                    )
                )
            }
            weekIdx++
            start += 7
        }

        return OfflineValidationReport(
            errors = errors,
            checkedDays = plan.size
        )
    }

    private fun validateSingleDay(
        day: OfflineDayPlan,
        prev: OfflineDayPlan?,
        curryFishMapping: Map<Long, Set<Long>>?,
        errors: MutableList<ValidationIssue>
    ) {
        val all = OfflineMealRuleEngine.allFoodsOf(day)
        val lunch = day.lunch

        // 5.1 Breakfast & Structure
        if (day.breakfast.group != OfflineFoodGroup.BREAKFAST) {
            errors.add(
                ValidationIssue(
                    rule = "5.1 সকালের খাবার",
                    date = day.date,
                    message = "${day.date}: সকালের খাবারে সকালের ক্যাটেগরির ১টি আইটেম থাকতে হবে।"
                )
            )
        }

        if (day.kind == DayKind.BHORTA) {
            if (lunch.bhortas.size != 2 || lunch.bhortas.any { it.group != OfflineFoodGroup.BHORTA }) {
                errors.add(
                    ValidationIssue(
                        rule = "5.1 ভর্তা দিবস",
                        date = day.date,
                        message = "${day.date}: ভর্তার দিনে ঠিক ২টি ভিন্ন ভর্তা থাকতে হবে।"
                    )
                )
            }
            if (lunch.dal == null || lunch.fry != null || lunch.main.isNotEmpty() || lunch.salad != null) {
                errors.add(
                    ValidationIssue(
                        rule = "5.1 ভর্তা দিবস",
                        date = day.date,
                        message = "${day.date}: ভর্তার দিনে ভর্তা + ডাল ছাড়া ভাজি/মূল তরকারি/সালাদ রাখা যাবে না।"
                    )
                )
            }
            val dinner = day.dinner
            if (dinner == null || dinner.group != OfflineFoodGroup.CURRY || dinner.type != OfflineFoodRuleType.VEG) {
                errors.add(
                    ValidationIssue(
                        rule = "5.7 রাতের খাবার",
                        date = day.date,
                        message = "${day.date}: ভর্তার দিনে রাতে ঠিক ১টি নিরামিষ তরকারি থাকতে হবে (C14/C15/C20 নয়)।"
                    )
                )
            }
        } else {
            if (lunch.fry == null || lunch.fry.group != OfflineFoodGroup.FRY) {
                errors.add(
                    ValidationIssue(
                        rule = "5.1 দুপুরের ভাজি",
                        date = day.date,
                        message = "${day.date}: সাধারণ দিনে দুপুরে ঠিক ১টি ভাজি থাকতে হবে।"
                    )
                )
            }
            val combo = OfflineMealRuleEngine.comboOf(day)
            if (combo == null || lunch.bhortas.isNotEmpty()) {
                errors.add(
                    ValidationIssue(
                        rule = "5.1 দুপুরের কম্বো",
                        date = day.date,
                        message = "${day.date}: সাধারণ দিনে দুপুরে মাংস, অথবা (মাছ + তরকারি), অথবা (ডিম + নিরামিষ তরকারি) থাকতে হবে।"
                    )
                )
            } else if (combo == LunchCombo.FISH) {
                val fish = lunch.main[0]
                val curry = lunch.main[1]
                if (!OfflineMealRuleEngine.fishAllowed(curry, fish, curryFishMapping)) {
                    errors.add(
                        ValidationIssue(
                            rule = "5.6 তরকারি-মাছ ম্যাপিং",
                            date = day.date,
                            message = "${day.date}: '${curry.name}'-এর সাথে '${fish.name}' ম্যাপিংয়ে অনুমোদিত নয়।"
                        )
                    )
                }
            }
            if (day.dinner != null) {
                errors.add(
                    ValidationIssue(
                        rule = "5.7 রাতের খাবার",
                        date = day.date,
                        message = "${day.date}: সাধারণ দিনে রাতের খাবার থাকবে না।"
                    )
                )
            }
        }

        // 5.2 Same-day uniqueness
        var sameDayDupFound = false
        for (i in all.indices) {
            if (sameDayDupFound) break
            for (j in i + 1 until all.size) {
                if (OfflineMealRuleEngine.sameFood(all[i], all[j])) {
                    errors.add(
                        ValidationIssue(
                            rule = "5.2 একই দিনে পুনরাবৃত্তি",
                            date = day.date,
                            message = "${day.date}: একই দিনে সমতুল্য বা একই খাবার ('${all[i].name}' / '${all[j].name}') রাখা হয়েছে।"
                        )
                    )
                    sameDayDupFound = true
                    break
                }
            }
        }

        // 5.5 Meat day => no চামড়া ভাজি
        if (OfflineMealRuleEngine.isMeatDay(day) && lunch.fry?.isSkinFry == true) {
            errors.add(
                ValidationIssue(
                    rule = "5.5 চামড়া ভাজি",
                    date = day.date,
                    message = "${day.date}: মাংসের দিনে 'চামড়া ভাজি' রাখা যাবে না।"
                )
            )
        }

        // 5.3 & 5.4 Previous-day rules
        if (prev != null) {
            val prevFoods = OfflineMealRuleEngine.allFoodsOf(prev)
            val repeated = all.firstOrNull { c -> prevFoods.any { p -> OfflineMealRuleEngine.sameFood(c, p) } }
            if (repeated != null) {
                errors.add(
                    ValidationIssue(
                        rule = "5.3 আগের দিনের পুনরাবৃত্তি",
                        date = day.date,
                        message = "${day.date}: আগের দিনের (${prev.date}) খাবার '${repeated.name}' আজ পুনরাবৃত্তি হয়েছে।"
                    )
                )
            }
            if (OfflineMealRuleEngine.isFishDay(day) && OfflineMealRuleEngine.isFishDay(prev)) {
                errors.add(
                    ValidationIssue(
                        rule = "5.4 পরপর মাছ",
                        date = day.date,
                        message = "${day.date}: পরপর দুই দিন মাছ রাখা যাবে না।"
                    )
                )
            }
            if (OfflineMealRuleEngine.isMeatDay(day) && OfflineMealRuleEngine.isMeatDay(prev)) {
                errors.add(
                    ValidationIssue(
                        rule = "5.4 পরপর মাংস",
                        date = day.date,
                        message = "${day.date}: পরপর দুই দিন মাংস রাখা যাবে না।"
                    )
                )
            }
            if (OfflineMealRuleEngine.isEggDay(day) && OfflineMealRuleEngine.isEggDay(prev)) {
                errors.add(
                    ValidationIssue(
                        rule = "5.4 পরপর ডিম",
                        date = day.date,
                        message = "${day.date}: পরপর দুই দিন ডিম রাখা যাবে না।"
                    )
                )
            }
            if (OfflineMealRuleEngine.isBhortaDay(day) && OfflineMealRuleEngine.isBhortaDay(prev)) {
                errors.add(
                    ValidationIssue(
                        rule = "5.4 পরপর ভর্তা",
                        date = day.date,
                        message = "${day.date}: পরপর দুই দিন ভর্তার দিন রাখা যাবে না।"
                    )
                )
            }
        }
    }
}
