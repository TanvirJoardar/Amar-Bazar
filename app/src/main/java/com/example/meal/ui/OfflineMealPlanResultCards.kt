package com.example.meal.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.BengaliFormatter
import com.example.meal.domain.MealCalendarHelper
import com.example.meal.domain.offline.DayKind
import com.example.meal.domain.offline.LunchCombo
import com.example.meal.domain.offline.OfflineDayPlan
import com.example.meal.domain.offline.OfflineMealRuleEngine
import com.example.meal.domain.offline.OfflineValidationReport
import com.example.ui.components.AppCard
import com.example.ui.theme.BazarTheme
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

private data class ChipPairColor(val bg: Color, val fg: Color)

@Composable
private fun rememberOfflinePalette(): Map<String, ChipPairColor> {
    val isDark = isSystemInDarkTheme()
    return remember(isDark) {
        if (!isDark) {
            mapOf(
                "BF" to ChipPairColor(Color(0xFFEEF2FF), Color(0xFF3730A3)),
                "FRY" to ChipPairColor(Color(0xFFDCFCE7), Color(0xFF166534)),
                "MEAT" to ChipPairColor(Color(0xFFFDE8E8), Color(0xFFB42318)),
                "FISH" to ChipPairColor(Color(0xFFE0F2FE), Color(0xFF0369A1)),
                "EGG" to ChipPairColor(Color(0xFFFEF3C7), Color(0xFF92400E)),
                "CURRY" to ChipPairColor(Color(0xFFEDE9FE), Color(0xFF5B21B6)),
                "BHORTA" to ChipPairColor(Color(0xFFFFEDD5), Color(0xFF9A3412)),
                "BHORTA_TAG" to ChipPairColor(Color(0xFFFFF2E5), Color(0xFF9A4B00)),
                "DAL" to ChipPairColor(Color(0xFFFEF9C3), Color(0xFF854D0E)),
                "SALAD" to ChipPairColor(Color(0xFFCCFBF1), Color(0xFF115E59))
            )
        } else {
            mapOf(
                "BF" to ChipPairColor(Color(0xFF23264A), Color(0xFFC7D2FE)),
                "FRY" to ChipPairColor(Color(0xFF143320), Color(0xFF86EFAC)),
                "MEAT" to ChipPairColor(Color(0xFF3D1A1C), Color(0xFFFCA5A5)),
                "FISH" to ChipPairColor(Color(0xFF112F42), Color(0xFF7DD3FC)),
                "EGG" to ChipPairColor(Color(0xFF3B2E12), Color(0xFFFCD34D)),
                "CURRY" to ChipPairColor(Color(0xFF2D2047), Color(0xFFDDD6FE)),
                "BHORTA" to ChipPairColor(Color(0xFF3D2414), Color(0xFFFDBA74)),
                "BHORTA_TAG" to ChipPairColor(Color(0xFF3D2612), Color(0xFFFDBA74)),
                "DAL" to ChipPairColor(Color(0xFF383212), Color(0xFFFEF08A)),
                "SALAD" to ChipPairColor(Color(0xFF123632), Color(0xFF5EEAD4))
            )
        }
    }
}

private fun formatBnDateLabel(dateIso: String): String {
    return try {
        val ld = LocalDate.parse(dateIso)
        val millis = ld.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val fmt = SimpleDateFormat("EEEE d MMMM", Locale.forLanguageTag("bn-BD"))
        BengaliFormatter.toBengaliDigits(fmt.format(Date(millis)))
    } catch (_: Exception) {
        BengaliFormatter.toBengaliDigits(dateIso)
    }
}

@Composable
internal fun OfflineStatsRow(
    selectedFoodCount: Int,
    plan: List<OfflineDayPlan>
) {
    val plannedDays = plan.size
    val dalDays = plan.count { it.lunch.dal != null }
    val bhortaDays = plan.count { it.kind == DayKind.BHORTA }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatBox("নির্বাচিত", selectedFoodCount, Modifier.weight(1f))
        StatBox("দিন", plannedDays, Modifier.weight(1f))
        StatBox("ডাল দিন", dalDays, Modifier.weight(1f))
        StatBox("ভর্তার দিন", bhortaDays, Modifier.weight(1f))
    }
}

@Composable
private fun StatBox(label: String, value: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = BazarTheme.colors.card,
        border = BorderStroke(1.dp, BazarTheme.colors.bd)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = BengaliFormatter.toBengaliDigits(value.toString()),
                color = BazarTheme.colors.pr,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Text(
                text = label,
                color = BazarTheme.colors.mu,
                fontSize = 11.sp
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OfflineColorLegend() {
    val palette = rememberOfflinePalette()
    val entries = listOf(
        "সকাল" to palette.getValue("BF"),
        "ভাজি" to palette.getValue("FRY"),
        "মাংস" to palette.getValue("MEAT"),
        "মাছ" to palette.getValue("FISH"),
        "ডিম" to palette.getValue("EGG"),
        "তরকারি" to palette.getValue("CURRY"),
        "ভর্তা" to palette.getValue("BHORTA"),
        "ডাল" to palette.getValue("DAL"),
        "সালাদ" to palette.getValue("SALAD")
    )

    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_color_legend")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "রঙের পরিচিতি (আইটেম দীর্ঘক্ষণ চেপে ধরে ধরন দেখুন)",
                color = BazarTheme.colors.mu,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                entries.forEach { (label, pair) ->
                    Surface(shape = RoundedCornerShape(999.dp), color = pair.bg) {
                        Text(
                            text = label,
                            color = pair.fg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun OfflineWeekSwitcherAndCards(
    plan: List<OfflineDayPlan>,
    dalMin: Int,
    selectedWeekIndex: Int, // 0 = all weeks, 1..N = 7-day chunk
    onSelectWeekIndex: (Int) -> Unit
) {
    val weeks = remember(plan) { plan.chunked(7) }
    val safeSelectedWeek = if (selectedWeekIndex in 0..weeks.size) selectedWeekIndex else 1

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Automatic 7-day section switcher (defaults to current date's section)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = safeSelectedWeek == 0,
                onClick = { onSelectWeekIndex(0) },
                label = {
                    Text(
                        "সব (${BengaliFormatter.toBengaliDigits(plan.size.toString())} দিন)",
                        fontSize = 11.sp
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BazarTheme.colors.pr,
                    selectedLabelColor = Color.White
                ),
                modifier = Modifier.testTag("offline_week_tab_all")
            )
            weeks.forEachIndexed { idx, chunk ->
                val dayNum = chunk.first().date.split("-").lastOrNull()?.toIntOrNull() ?: 1
                val wNum = MealCalendarHelper.weekNumberForDay(dayNum)
                val startDay = chunk.first().date.takeLast(2).toIntOrNull() ?: 1
                val endDay = chunk.last().date.takeLast(2).toIntOrNull() ?: startDay
                FilterChip(
                    selected = safeSelectedWeek == (idx + 1) || (safeSelectedWeek == 0 && weeks.size == 1),
                    onClick = { onSelectWeekIndex(idx + 1) },
                    label = {
                        Text(
                            "সপ্তাহ ${BengaliFormatter.toBengaliDigits(wNum.toString())} (${BengaliFormatter.toBengaliDigits(startDay.toString())}-${BengaliFormatter.toBengaliDigits(endDay.toString())})",
                            fontSize = 11.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BazarTheme.colors.pr2,
                        selectedLabelColor = BazarTheme.colors.pr
                    ),
                    modifier = Modifier.testTag("offline_week_tab_$wNum")
                )
            }
        }

        val visibleWeeks = if (safeSelectedWeek == 0) {
            weeks.map { chunk ->
                val dayNum = chunk.first().date.split("-").lastOrNull()?.toIntOrNull() ?: 1
                MealCalendarHelper.weekNumberForDay(dayNum) to chunk
            }
        } else {
            val chunk = weeks[safeSelectedWeek - 1]
            val dayNum = chunk.first().date.split("-").lastOrNull()?.toIntOrNull() ?: 1
            listOf(MealCalendarHelper.weekNumberForDay(dayNum) to chunk)
        }

        visibleWeeks.forEach { (weekNumber, chunk) ->
            val actualDal = chunk.count { it.lunch.dal != null }
            val requiredDal = OfflineMealRuleEngine.weekRequiredDalDays(chunk.size, dalMin)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BazarTheme.colors.pr2,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "সপ্তাহ ${BengaliFormatter.toBengaliDigits(weekNumber.toString())}",
                            color = BazarTheme.colors.pr,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "${formatBnDateLabel(chunk.first().date)} – ${formatBnDateLabel(chunk.last().date)}",
                            color = BazarTheme.colors.tx,
                            fontSize = 11.sp
                        )
                    }
                    Text(
                        text = "ডাল ${BengaliFormatter.toBengaliDigits(actualDal.toString())} দিন (ন্যূনতম ${BengaliFormatter.toBengaliDigits(requiredDal.toString())})",
                        color = if (actualDal >= requiredDal) BazarTheme.colors.pr else BazarTheme.colors.rd,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }

            chunk.forEach { day ->
                OfflineDayCard(day = day)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun OfflineDayCard(day: OfflineDayPlan) {
    val palette = rememberOfflinePalette()
    val context = LocalContext.current
    val isBhorta = day.kind == DayKind.BHORTA
    val combo = if (isBhorta) null else OfflineMealRuleEngine.comboOf(day)

    val dayTagText = if (isBhorta) "ভর্তার দিন" else "সাধারণ · ${combo?.labelBn.orEmpty()}"
    val dayTagColor = when {
        isBhorta -> palette.getValue("BHORTA_TAG")
        combo == LunchCombo.MEAT -> palette.getValue("MEAT")
        combo == LunchCombo.FISH -> palette.getValue("FISH")
        else -> palette.getValue("EGG")
    }

    val lunchChips: List<Triple<String, ChipPairColor, String>> = if (isBhorta) {
        buildList {
            day.lunch.bhortas.forEach { add(Triple(it.name, palette.getValue("BHORTA"), "ভর্তা")) }
            day.lunch.dal?.let { add(Triple(it.name, palette.getValue("DAL"), "ডাল")) }
        }
    } else {
        buildList {
            day.lunch.fry?.let { add(Triple(it.name, palette.getValue("FRY"), "ভাজি")) }
            val main = day.lunch.main
            if (main.isNotEmpty()) {
                val mainColor = when (combo) {
                    LunchCombo.MEAT -> palette.getValue("MEAT")
                    LunchCombo.FISH -> palette.getValue("FISH")
                    else -> palette.getValue("EGG")
                }
                add(Triple(main[0].name, mainColor, combo?.labelBn ?: "মূল"))
                if (main.size > 1) {
                    add(Triple(main[1].name, palette.getValue("CURRY"), "তরকারি"))
                }
            }
            day.lunch.dal?.let { add(Triple(it.name, palette.getValue("DAL"), "ডাল")) }
            day.lunch.salad?.let { add(Triple(it.name, palette.getValue("SALAD"), "সালাদ")) }
        }
    }

    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_day_card_${day.date}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatBnDateLabel(day.date),
                        color = BazarTheme.colors.tx,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = day.date,
                        color = BazarTheme.colors.mu,
                        fontSize = 11.sp
                    )
                }
                Surface(shape = RoundedCornerShape(999.dp), color = dayTagColor.bg) {
                    Text(
                        text = dayTagText,
                        color = dayTagColor.fg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = BazarTheme.colors.bd.copy(alpha = 0.6f))

            // Breakfast row
            OfflineSlotRow(
                slotLabel = "সকালের খাবার",
                chips = listOf(Triple(day.breakfast.name, palette.getValue("BF"), "সকালের খাবার")),
                onChipLongPress = { role ->
                    Toast.makeText(context, "ধরন: $role", Toast.LENGTH_SHORT).show()
                }
            )

            // Lunch row
            OfflineSlotRow(
                slotLabel = "দুপুর · ভাত",
                chips = lunchChips,
                onChipLongPress = { role ->
                    Toast.makeText(context, "ধরন: $role", Toast.LENGTH_SHORT).show()
                }
            )

            // Dinner row
            OfflineSlotRow(
                slotLabel = "রাতের খাবার",
                chips = day.dinner?.let {
                    listOf(Triple(it.name, palette.getValue("CURRY"), "নিরামিষ তরকারি"))
                }.orEmpty(),
                onChipLongPress = { role ->
                    Toast.makeText(context, "ধরন: $role", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun OfflineSlotRow(
    slotLabel: String,
    chips: List<Triple<String, ChipPairColor, String>>,
    onChipLongPress: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = slotLabel,
            color = BazarTheme.colors.mu,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        if (chips.isEmpty()) {
            Text(text = "—", color = BazarTheme.colors.mu, fontSize = 13.sp)
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                chips.forEach { (name, pair, role) ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = pair.bg,
                        modifier = Modifier.combinedClickable(
                            onClick = {},
                            onLongClick = { onChipLongPress(role) }
                        )
                    ) {
                        Text(
                            text = name,
                            color = pair.fg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun OfflineValidationReportCard(
    report: OfflineValidationReport,
    dalMin: Int
) {
    val isValid = report.isValid
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_validation_report"),
        backgroundColor = if (isValid) BazarTheme.colors.pr2 else BazarTheme.colors.deleteBg,
        borderColor = if (isValid) BazarTheme.colors.pr else BazarTheme.colors.rd
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isValid) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (isValid) BazarTheme.colors.pr else BazarTheme.colors.rd,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (isValid) {
                        "সব Hard Rules Pass করেছে · ${BengaliFormatter.toBengaliDigits(report.checkedDays.toString())} দিন পরীক্ষা করা হয়েছে"
                    } else {
                        "নিয়ম ভঙ্গ পাওয়া গেছে (${BengaliFormatter.toBengaliDigits(report.errors.size.toString())}টি) · ${BengaliFormatter.toBengaliDigits(report.checkedDays.toString())} দিন পরীক্ষা করা হয়েছে"
                    },
                    color = if (isValid) BazarTheme.colors.pr else BazarTheme.colors.rd,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            if (isValid) {
                val rulesChecked = listOf(
                    "সকালে একটি আইটেম; সাধারণ দিনে ভাজি + (মাংস | মাছ + তরকারি | ডিম + নিরামিষ তরকারি)",
                    "প্রতি সপ্তাহে ন্যূনতম ডালের দিন (${BengaliFormatter.toBengaliDigits(dalMin.toString())})",
                    "একই দিনে একই বা সমতুল্য খাবার নেই",
                    "আগের দিনের কোনো খাবার পরের দিনে নেই",
                    "পরপর মাছ, মাংস, ডিম ও ভর্তার দিন নেই",
                    "মাংসের দিনে চামড়া ভাজি নেই",
                    "ভর্তার দিনের কাঠামো (২ ভর্তা + ডাল, রাতে ১টি নিরামিষ তরকারি) এবং তরকারি ↔ মাছ ম্যাপিং"
                )
                rulesChecked.forEach { ruleText ->
                    Text(
                        text = "• $ruleText",
                        color = BazarTheme.colors.tx,
                        fontSize = 12.sp
                    )
                }
            } else {
                report.errors.forEach { err ->
                    Text(
                        text = "• [${err.rule}] ${err.message}",
                        color = BazarTheme.colors.rd,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "নোট: ${report.boundaryNote}",
                color = BazarTheme.colors.mu,
                fontSize = 11.sp
            )
        }
    }
}
