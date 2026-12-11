package com.example.meal.domain.offline

import org.json.JSONArray
import org.json.JSONObject

object OfflineMealExporter {

    fun toJson(plan: List<OfflineDayPlan>): String {
        val arr = JSONArray()
        for (day in plan) {
            val obj = JSONObject()
            obj.put("date", day.date)
            obj.put("dayType", day.kind.name)
            obj.put(
                "lunchCombo",
                if (day.kind == DayKind.BHORTA) JSONObject.NULL else (OfflineMealRuleEngine.comboOf(day)?.name ?: JSONObject.NULL)
            )
            obj.put("breakfast", day.breakfast.name)

            val lunchObj = JSONObject().apply {
                put("base", "ভাত")
                put("fry", day.lunch.fry?.name ?: JSONObject.NULL)
                put("main", JSONArray().apply { day.lunch.main.forEach { put(it.name) } })
                put("bhortas", JSONArray().apply { day.lunch.bhortas.forEach { put(it.name) } })
                put("dal", day.lunch.dal?.name ?: JSONObject.NULL)
                put("salad", day.lunch.salad?.name ?: JSONObject.NULL)
            }
            obj.put("lunch", lunchObj)

            if (day.dinner != null) {
                obj.put("dinner", JSONObject().put("curry", day.dinner.name))
            } else {
                obj.put("dinner", JSONObject.NULL)
            }
            arr.put(obj)
        }
        return arr.toString(2)
    }

    fun toCsv(plan: List<OfflineDayPlan>): String {
        val rows = mutableListOf(listOf("Date", "Day Type", "Breakfast", "Lunch", "Dinner"))
        for (day in plan) {
            val lunchNames = if (day.kind == DayKind.BHORTA) {
                (day.lunch.bhortas + listOfNotNull(day.lunch.dal)).map { it.name }
            } else {
                (listOfNotNull(day.lunch.fry) + day.lunch.main + listOfNotNull(day.lunch.dal, day.lunch.salad))
                    .map { it.name }
            }
            rows.add(
                listOf(
                    day.date,
                    day.kind.name,
                    day.breakfast.name,
                    lunchNames.joinToString(" + "),
                    day.dinner?.name.orEmpty()
                )
            )
        }
        val body = rows.joinToString("\r\n") { row ->
            row.joinToString(",") { cell ->
                "\"" + cell.replace("\"", "\"\"") + "\""
            }
        }
        return "\uFEFF$body"
    }

    fun toShareText(plan: List<OfflineDayPlan>): String {
        return buildString {
            appendLine("অফলাইন মিল প্ল্যান (${plan.firstOrNull()?.date.orEmpty()} – ${plan.lastOrNull()?.date.orEmpty()})")
            appendLine("====================================")
            plan.forEach { day ->
                val tag = if (day.kind == DayKind.BHORTA) {
                    "ভর্তার দিন"
                } else {
                    "সাধারণ · ${OfflineMealRuleEngine.comboOf(day)?.labelBn.orEmpty()}"
                }
                appendLine("${day.date} [$tag]")
                appendLine("  সকাল: ${day.breakfast.name}")
                val lunchItems = if (day.kind == DayKind.BHORTA) {
                    (day.lunch.bhortas + listOfNotNull(day.lunch.dal)).joinToString(" + ") { it.name }
                } else {
                    (listOfNotNull(day.lunch.fry) + day.lunch.main + listOfNotNull(day.lunch.dal, day.lunch.salad))
                        .joinToString(" + ") { it.name }
                }
                appendLine("  দুপুর (ভাত): $lunchItems")
                day.dinner?.let { appendLine("  রাত: ${it.name}") }
            }
        }
    }

    fun encodeCacheJson(plan: List<OfflineDayPlan>): String {
        val arr = JSONArray()
        for (day in plan) {
            val obj = JSONObject().apply {
                put("date", day.date)
                put("kind", day.kind.name)
                put("breakfastId", day.breakfast.id)
                put("fryId", day.lunch.fry?.id ?: -1L)
                put("mainIds", JSONArray().apply { day.lunch.main.forEach { put(it.id) } })
                put("bhortaIds", JSONArray().apply { day.lunch.bhortas.forEach { put(it.id) } })
                put("dalId", day.lunch.dal?.id ?: -1L)
                put("saladId", day.lunch.salad?.id ?: -1L)
                put("dinnerId", day.dinner?.id ?: -1L)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeCacheJson(json: String, foodById: Map<Long, OfflineFoodItem>): List<OfflineDayPlan> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            val result = mutableListOf<OfflineDayPlan>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val date = obj.optString("date")
                val kind = runCatching { DayKind.valueOf(obj.optString("kind", "NORMAL")) }
                    .getOrDefault(DayKind.NORMAL)
                val bf = foodById[obj.optLong("breakfastId")] ?: return emptyList()
                val fryId = obj.optLong("fryId", -1L)
                val fry = if (fryId > 0) foodById[fryId] else null

                val mainArr = obj.optJSONArray("mainIds")
                val main = mutableListOf<OfflineFoodItem>()
                if (mainArr != null) {
                    for (j in 0 until mainArr.length()) {
                        foodById[mainArr.optLong(j)]?.let { main.add(it) }
                    }
                }

                val bhortaArr = obj.optJSONArray("bhortaIds")
                val bhortas = mutableListOf<OfflineFoodItem>()
                if (bhortaArr != null) {
                    for (j in 0 until bhortaArr.length()) {
                        foodById[bhortaArr.optLong(j)]?.let { bhortas.add(it) }
                    }
                }

                val dalId = obj.optLong("dalId", -1L)
                val dal = if (dalId > 0) foodById[dalId] else null
                val saladId = obj.optLong("saladId", -1L)
                val salad = if (saladId > 0) foodById[saladId] else null
                val dinnerId = obj.optLong("dinnerId", -1L)
                val dinner = if (dinnerId > 0) foodById[dinnerId] else null

                result.add(
                    OfflineDayPlan(
                        date = date,
                        kind = kind,
                        breakfast = bf,
                        lunch = OfflineLunch(
                            fry = fry,
                            main = main,
                            bhortas = bhortas,
                            dal = dal,
                            salad = salad
                        ),
                        dinner = dinner
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}
