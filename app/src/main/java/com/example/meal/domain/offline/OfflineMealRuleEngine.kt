package com.example.meal.domain.offline

data class FishCurryPair(
    val curry: OfflineFoodItem,
    val allowedFishes: List<OfflineFoodItem>
)

data class OfflineFoodPools(
    val breakfast: List<OfflineFoodItem>,
    val fry: List<OfflineFoodItem>,
    val meat: List<OfflineFoodItem>,
    val fish: List<OfflineFoodItem>,
    val eggItems: List<OfflineFoodItem>,
    val curry: List<OfflineFoodItem>,
    val vegCurry: List<OfflineFoodItem>,
    val fishCurry: List<FishCurryPair>,
    val bhorta: List<OfflineFoodItem>,
    val dal: List<OfflineFoodItem>,
    val salad: List<OfflineFoodItem>,
    val combos: List<LunchCombo>,
    val bhortaOk: Boolean
)

object OfflineMealRuleEngine {

    fun sameFood(a: OfflineFoodItem, b: OfflineFoodItem): Boolean {
        return a.id == b.id || (a.canonical.isNotEmpty() && a.canonical == b.canonical)
    }

    fun allFoodsOf(day: OfflineDayPlan): List<OfflineFoodItem> {
        val lunch = day.lunch
        return buildList {
            add(day.breakfast)
            lunch.fry?.let { add(it) }
            addAll(lunch.main)
            addAll(lunch.bhortas)
            lunch.dal?.let { add(it) }
            lunch.salad?.let { add(it) }
            day.dinner?.let { add(it) }
        }
    }

    fun allIdsOf(day: OfflineDayPlan): List<Long> = allFoodsOf(day).map { it.id }

    fun hasType(day: OfflineDayPlan, type: OfflineFoodRuleType): Boolean {
        return allFoodsOf(day).any { it.type == type }
    }

    fun isMeatDay(day: OfflineDayPlan): Boolean = hasType(day, OfflineFoodRuleType.MEAT)

    fun isFishDay(day: OfflineDayPlan): Boolean = hasType(day, OfflineFoodRuleType.FISH)

    fun isEggDay(day: OfflineDayPlan): Boolean = hasType(day, OfflineFoodRuleType.EGG)

    fun isBhortaDay(day: OfflineDayPlan): Boolean = day.kind == DayKind.BHORTA

    fun comboOf(day: OfflineDayPlan): LunchCombo? {
        if (day.kind != DayKind.NORMAL) return null
        val main = day.lunch.main
        if (main.size == 1 && main[0].group == OfflineFoodGroup.MEAT) {
            return LunchCombo.MEAT
        }
        if (main.size == 2 && main[1].group == OfflineFoodGroup.CURRY) {
            if (main[0].group == OfflineFoodGroup.FISH) return LunchCombo.FISH
            if (main[0].group == OfflineFoodGroup.EGG && main[1].type == OfflineFoodRuleType.VEG) {
                return LunchCombo.EGG
            }
        }
        return null
    }

    /**
     * Missing key in [curryFishMapping] means default = all fishes are allowed for that curry.
     * Empty set for a key means NO fish is allowed for that curry.
     */
    fun fishAllowed(
        curry: OfflineFoodItem,
        fish: OfflineFoodItem,
        curryFishMapping: Map<Long, Set<Long>>?
    ): Boolean {
        if (curryFishMapping == null) return true
        val allowedSet = curryFishMapping[curry.id] ?: return true
        return fish.id in allowedSet
    }

    fun sameDayValid(
        day: OfflineDayPlan,
        curryFishMapping: Map<Long, Set<Long>>? = null
    ): Boolean {
        val all = allFoodsOf(day)
        if (day.breakfast.group != OfflineFoodGroup.BREAKFAST) return false

        // 5.2 Same-day uniqueness
        for (i in all.indices) {
            for (j in i + 1 until all.size) {
                if (sameFood(all[i], all[j])) return false
            }
        }

        val lunch = day.lunch
        // 5.5 Meat day => no চামড়া ভাজি (F08)
        if (isMeatDay(day) && lunch.fry != null && lunch.fry.isSkinFry) {
            return false
        }

        if (day.kind == DayKind.BHORTA) {
            if (lunch.bhortas.size != 2 || lunch.dal == null || lunch.fry != null || lunch.main.isNotEmpty() || lunch.salad != null) {
                return false
            }
            if (lunch.bhortas.any { it.group != OfflineFoodGroup.BHORTA }) return false
            if (lunch.bhortas.any { it.type == OfflineFoodRuleType.FISH || it.type == OfflineFoodRuleType.MEAT }) return false
            val dinner = day.dinner ?: return false
            if (dinner.type != OfflineFoodRuleType.VEG || dinner.group != OfflineFoodGroup.CURRY) return false
        } else {
            if (lunch.fry == null || lunch.fry.group != OfflineFoodGroup.FRY) return false
            val combo = comboOf(day) ?: return false
            if (day.dinner != null || lunch.bhortas.isNotEmpty()) return false
            if (combo == LunchCombo.FISH && !fishAllowed(lunch.main[1], lunch.main[0], curryFishMapping)) {
                return false
            }
        }

        return true
    }

    fun previousDayValid(day: OfflineDayPlan, prev: OfflineDayPlan?): Boolean {
        if (prev == null) return true
        val prevFoods = allFoodsOf(prev)
        val currFoods = allFoodsOf(day)
        if (currFoods.any { c -> prevFoods.any { p -> sameFood(c, p) } }) return false
        if (isFishDay(day) && isFishDay(prev)) return false
        if (isMeatDay(day) && isMeatDay(prev)) return false
        if (isEggDay(day) && isEggDay(prev)) return false
        if (isBhortaDay(day) && isBhortaDay(prev)) return false
        return true
    }

    fun weekLengths(totalDays: Int): List<Int> {
        if (totalDays <= 0) return emptyList()
        val lengths = mutableListOf<Int>()
        var i = 0
        while (i < totalDays) {
            lengths.add(minOf(7, totalDays - i))
            i += 7
        }
        return lengths
    }

    fun weekRequiredDalDays(weekLength: Int, dalMin: Int): Int {
        if (weekLength <= 0 || dalMin <= 0) return 0
        return (dalMin * weekLength) / 7
    }

    fun makePools(
        allFoods: List<OfflineFoodItem>,
        curryFishMapping: Map<Long, Set<Long>>? = null
    ): OfflineFoodPools {
        val selected = allFoods.filter { it.selected }
        val breakfast = selected.filter { it.group == OfflineFoodGroup.BREAKFAST }
        val fry = selected.filter { it.group == OfflineFoodGroup.FRY }
        val meat = selected.filter { it.group == OfflineFoodGroup.MEAT }
        val fish = selected.filter { it.group == OfflineFoodGroup.FISH }
        val eggItems = selected.filter { it.group == OfflineFoodGroup.EGG }
        val curry = selected.filter { it.group == OfflineFoodGroup.CURRY }
        val vegCurry = curry.filter { it.type == OfflineFoodRuleType.VEG }
        val fishCurry = curry.mapNotNull { c ->
            val allowed = fish.filter { f -> fishAllowed(c, f, curryFishMapping) }
            if (allowed.isNotEmpty()) FishCurryPair(curry = c, allowedFishes = allowed) else null
        }
        val bhorta = selected.filter { it.group == OfflineFoodGroup.BHORTA }
        val dal = selected.filter { it.group == OfflineFoodGroup.DAL }
        val salad = selected.filter { it.group == OfflineFoodGroup.SALAD }

        val combos = buildList {
            if (meat.isNotEmpty()) add(LunchCombo.MEAT)
            if (fishCurry.isNotEmpty()) add(LunchCombo.FISH)
            if (eggItems.isNotEmpty() && vegCurry.isNotEmpty()) add(LunchCombo.EGG)
        }
        val bhortaOk = bhorta.size >= 2 && dal.isNotEmpty() && vegCurry.isNotEmpty()

        return OfflineFoodPools(
            breakfast = breakfast,
            fry = fry,
            meat = meat,
            fish = fish,
            eggItems = eggItems,
            curry = curry,
            vegCurry = vegCurry,
            fishCurry = fishCurry,
            bhorta = bhorta,
            dal = dal,
            salad = salad,
            combos = combos,
            bhortaOk = bhortaOk
        )
    }

    fun validateRequired(
        pools: OfflineFoodPools,
        totalDays: Int,
        dalMin: Int
    ): List<String> {
        val errors = mutableListOf<String>()
        if (pools.breakfast.isEmpty()) {
            errors.add("কমপক্ষে ১টি সকালের খাবার Select করুন।")
        }
        if (pools.fry.isEmpty()) {
            errors.add("কমপক্ষে ১টি ভাজি Select করুন।")
        }
        if (pools.combos.isEmpty()) {
            errors.add("দুপুরের জন্য অন্তত একটি কম্বিনেশন দরকার: মাংস, অথবা (মাছ + তরকারি), অথবা (ডিম + নিরামিষ তরকারি)। মাছের জন্য “তরকারি ↔ মাছ ম্যাপিং”-ও দেখুন।")
        }
        val needsDal = weekLengths(totalDays).any { len -> weekRequiredDalDays(len, dalMin) > 0 }
        if (needsDal && pools.dal.isEmpty()) {
            errors.add("সপ্তাহে ন্যূনতম ডাল দিতে “ডাল রান্না” Select করতে হবে (অথবা ন্যূনতম ডাল ০ করুন)।")
        }
        return errors
    }
}
