package com.example.meal.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.OfflineGeneratorSettings
import com.example.domain.BengaliFormatter
import com.example.meal.domain.MealCalendarHelper
import com.example.meal.domain.WeekRange
import com.example.meal.domain.offline.OfflineMealExporter
import com.example.meal.domain.offline.OfflinePlanType
import com.example.ui.components.AppCard
import com.example.ui.components.AppDropdown
import com.example.ui.components.AppTextField
import com.example.ui.theme.BazarTheme
import java.time.LocalDate

@Composable
fun OfflineMealPlanSection(
    selectedFoodCount: Int,
    settings: OfflineGeneratorSettings,
    state: OfflinePlannerUiState,
    onUpdateSettings: (OfflineGeneratorSettings) -> Unit,
    onGenerate: (OfflineGeneratorSettings) -> Unit,
    onCancelGeneration: () -> Unit,
    onRevalidate: () -> Unit,
    onReset: () -> Unit,
    onSelectWeekIndex: (Int) -> Unit,
    onSaveToMonthlyPlan: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OfflineMealPlannerControlsSection(
            selectedFoodCount = selectedFoodCount,
            settings = settings,
            state = state,
            showExistingPlanShortcut = false,
            onUpdateSettings = onUpdateSettings,
            onGenerate = onGenerate,
            onCancelGeneration = onCancelGeneration,
            onReset = onReset,
            onOpenMealList = {}
        )
        OfflineMealListContent(
            selectedFoodCount = selectedFoodCount,
            settings = settings,
            state = state,
            onRevalidate = onRevalidate,
            onReset = onReset,
            onSelectWeekIndex = onSelectWeekIndex,
            onSaveToMonthlyPlan = onSaveToMonthlyPlan
        )
    }
}

@Composable
fun OfflineMealPlannerControlsSection(
    selectedFoodCount: Int,
    settings: OfflineGeneratorSettings,
    state: OfflinePlannerUiState,
    showExistingPlanShortcut: Boolean = true,
    onUpdateSettings: (OfflineGeneratorSettings) -> Unit,
    onGenerate: (OfflineGeneratorSettings) -> Unit,
    onCancelGeneration: () -> Unit,
    onReset: () -> Unit = {},
    onOpenMealList: () -> Unit = {}
) {
    val activePlanType = runCatching { OfflinePlanType.valueOf(settings.planType) }
        .getOrDefault(OfflinePlanType.MONTH)

    var showOfflineRules by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Generator Controls Card
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "অফলাইন মিল প্ল্যান সেটিংস (AI ছাড়া)",
                        color = BazarTheme.colors.tx,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = BazarTheme.colors.pr2
                    ) {
                        Text(
                            text = "${BengaliFormatter.toBengaliDigits(selectedFoodCount.toString())}টি নির্বাচিত",
                            color = BazarTheme.colors.pr,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Plan Type Segmented Control
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OfflinePlanType.entries.forEach { pt ->
                        FilterChip(
                            selected = activePlanType == pt,
                            onClick = { onUpdateSettings(settings.copy(planType = pt.name)) },
                            label = { Text(pt.labelBn, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BazarTheme.colors.pr,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("offline_plan_type_${pt.name.lowercase()}")
                        )
                    }
                }

                // Date Range Controls according to Plan Type
                when (activePlanType) {
                    OfflinePlanType.MONTH -> {
                        val parts = settings.monthKey.split("-")
                        val year = parts.getOrNull(0)?.toIntOrNull() ?: LocalDate.now().year
                        val month = (parts.getOrNull(1)?.toIntOrNull() ?: LocalDate.now().monthValue).coerceIn(1, 12)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BazarTheme.colors.bg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        val (pm, py) = MealCalendarHelper.previousMonthAndYear(month, year)
                                        val mk = String.format("%04d-%02d", py, pm)
                                        onUpdateSettings(settings.copy(monthKey = mk))
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.ChevronLeft, contentDescription = "আগের মাস")
                                }
                                Text(
                                    text = BengaliFormatter.formatMonthLabel(settings.monthKey),
                                    color = BazarTheme.colors.tx,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                IconButton(
                                    onClick = {
                                        val nm = if (month == 12) 1 else month + 1
                                        val ny = if (month == 12) year + 1 else year
                                        val mk = String.format("%04d-%02d", ny, nm)
                                        onUpdateSettings(settings.copy(monthKey = mk))
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.ChevronRight, contentDescription = "পরের মাস")
                                }
                            }
                        }
                    }

                    OfflinePlanType.WEEK -> {
                        val parts = settings.monthKey.split("-")
                        val year = parts.getOrNull(0)?.toIntOrNull() ?: LocalDate.now().year
                        val month = (parts.getOrNull(1)?.toIntOrNull() ?: LocalDate.now().monthValue).coerceIn(1, 12)
                        val weekRanges = remember(month, year) {
                            MealCalendarHelper.weekRangesForMonth(month, year)
                        }
                        val selectedRange = weekRanges.find { it.startDate == settings.weekStartDate }
                            ?: weekRanges.firstOrNull()

                        val weekLabels = remember(weekRanges) {
                            weekRanges.map { formatOfflineWeekDropdownLabel(it) }
                        }
                        val selectedLabel = selectedRange?.let { formatOfflineWeekDropdownLabel(it) }
                            ?: weekLabels.firstOrNull() ?: ""

                        LaunchedEffect(settings.monthKey) {
                            if (weekRanges.none { it.startDate == settings.weekStartDate }) {
                                weekRanges.firstOrNull()?.let {
                                    onUpdateSettings(settings.copy(weekStartDate = it.startDate))
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = BazarTheme.colors.bg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            val (pm, py) = MealCalendarHelper.previousMonthAndYear(month, year)
                                            val mk = String.format("%04d-%02d", py, pm)
                                            val newRanges = MealCalendarHelper.weekRangesForMonth(pm, py)
                                            val curWeekNum = selectedRange?.weekNumber ?: 1
                                            val targetRange = newRanges.find { it.weekNumber == curWeekNum } ?: newRanges.first()
                                            onUpdateSettings(settings.copy(monthKey = mk, weekStartDate = targetRange.startDate))
                                        },
                                        modifier = Modifier.size(48.dp).testTag("offline_week_prev_month_btn")
                                    ) {
                                        Icon(Icons.Default.ChevronLeft, contentDescription = "আগের মাস")
                                    }
                                    Text(
                                        text = BengaliFormatter.formatMonthLabel(settings.monthKey),
                                        color = BazarTheme.colors.tx,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    IconButton(
                                        onClick = {
                                            val nm = if (month == 12) 1 else month + 1
                                            val ny = if (month == 12) year + 1 else year
                                            val mk = String.format("%04d-%02d", ny, nm)
                                            val newRanges = MealCalendarHelper.weekRangesForMonth(nm, ny)
                                            val curWeekNum = selectedRange?.weekNumber ?: 1
                                            val targetRange = newRanges.find { it.weekNumber == curWeekNum } ?: newRanges.first()
                                            onUpdateSettings(settings.copy(monthKey = mk, weekStartDate = targetRange.startDate))
                                        },
                                        modifier = Modifier.size(48.dp).testTag("offline_week_next_month_btn")
                                    ) {
                                        Icon(Icons.Default.ChevronRight, contentDescription = "পরের মাস")
                                    }
                                }
                            }

                            AppDropdown(
                                items = weekLabels,
                                selectedItem = selectedLabel,
                                onItemSelected = { chosenLabel ->
                                    val idx = weekLabels.indexOf(chosenLabel)
                                    if (idx >= 0 && idx < weekRanges.size) {
                                        onUpdateSettings(settings.copy(weekStartDate = weekRanges[idx].startDate))
                                    }
                                },
                                label = "সপ্তাহ নির্বাচন করুন",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("offline_week_dropdown")
                            )
                        }
                    }

                    OfflinePlanType.CUSTOM -> {
                        var customDaysInput by remember(settings.customDays) {
                            mutableStateOf(settings.customDays.toString())
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppTextField(
                                value = settings.customStartDate,
                                onValueChange = { onUpdateSettings(settings.copy(customStartDate = it.trim())) },
                                label = "শুরুর তারিখ (YYYY-MM-DD)",
                                modifier = Modifier.weight(1.4f)
                            )
                            AppTextField(
                                value = customDaysInput,
                                onValueChange = { raw ->
                                    customDaysInput = raw
                                    val parsed = raw.toIntOrNull()
                                    if (parsed != null && parsed in 1..90) {
                                        onUpdateSettings(settings.copy(customDays = parsed))
                                    }
                                },
                                label = "দিন (১-৯০)",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.9f)
                            )
                        }
                    }
                }

                // Weekly Minimum Dal Days (0..3)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "সপ্তাহে ন্যূনতম ডাল রান্নার দিন",
                        color = BazarTheme.colors.tx,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 1, 2, 3).forEach { count ->
                            FilterChip(
                                selected = settings.dalMin == count,
                                onClick = { onUpdateSettings(settings.copy(dalMin = count)) },
                                label = {
                                    Text(
                                        "${BengaliFormatter.toBengaliDigits(count.toString())} দিন",
                                        fontSize = 12.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BazarTheme.colors.pr2,
                                    selectedLabelColor = BazarTheme.colors.pr
                                ),
                                modifier = Modifier.testTag("offline_dal_min_$count")
                            )
                        }
                    }
                    Text(
                        text = "ভর্তার দিনের ডালও এই হিসাবে ধরা হয়।",
                        color = BazarTheme.colors.mu,
                        fontSize = 11.sp
                    )
                }

                // Salad Frequency
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "সালাদ (ঐচ্ছিক)",
                        color = BazarTheme.colors.tx,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val saladOptions = listOf(
                            0.0 to "কখনো নয়",
                            0.4 to "মাঝে মাঝে",
                            0.85 to "প্রায় প্রতিদিন"
                        )
                        saladOptions.forEach { (prob, label) ->
                            FilterChip(
                                selected = kotlin.math.abs(settings.saladProb - prob) < 0.05,
                                onClick = { onUpdateSettings(settings.copy(saladProb = prob)) },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BazarTheme.colors.pr2,
                                    selectedLabelColor = BazarTheme.colors.pr
                                )
                            )
                        }
                    }
                }

                // Attempt Limit
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Generation attempt limit",
                        color = BazarTheme.colors.tx,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(100, 500, 1500, 3000).forEach { limit ->
                            FilterChip(
                                selected = settings.maxAttempts == limit,
                                onClick = { onUpdateSettings(settings.copy(maxAttempts = limit)) },
                                label = {
                                    Text(
                                        BengaliFormatter.toBengaliDigits(limit.toString()),
                                        fontSize = 12.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BazarTheme.colors.pr2,
                                    selectedLabelColor = BazarTheme.colors.pr
                                )
                            )
                        }
                    }
                }

                // Primary Generate / Cancel Button
                if (state.isGenerating) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BazarTheme.colors.pr2,
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = BazarTheme.colors.pr
                                )
                                Text(
                                    text = state.statusMessage ?: "তৈরি হচ্ছে...",
                                    color = BazarTheme.colors.pr,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onCancelGeneration,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("offline_cancel_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "বাতিল", tint = BazarTheme.colors.rd)
                        }
                    }
                } else {
                    Button(
                        onClick = { onGenerate(settings) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BazarTheme.colors.pr,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("offline_generate_btn")
                    ) {
                        Icon(Icons.Default.OfflineBolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("অফলাইন Meal Plan তৈরি", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }

                if (showExistingPlanShortcut && state.plan.isNotEmpty() && !state.isGenerating) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenMealList,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                                .testTag("offline_view_meal_list_btn")
                        ) {
                            Text(
                                text = "তৈরি করা মিল লিস্ট দেখুন (${BengaliFormatter.toBengaliDigits(state.plan.size.toString())} দিন)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = onReset,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(0.7f)
                                .height(48.dp)
                                .testTag("offline_reset_btn")
                        ) {
                            Text("Reset", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Error Card if generation failed
        state.errorMessage?.let { err ->
            AppCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offline_error_card"),
                backgroundColor = BazarTheme.colors.deleteBg,
                borderColor = BazarTheme.colors.rd
            ) {
                Text(
                    text = err,
                    color = BazarTheme.colors.rd,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Rules Summary Notice Card
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = BazarTheme.colors.bg
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "অফলাইন নিয়ম সংক্ষেপ",
                        color = BazarTheme.colors.tx,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    IconButton(
                        onClick = { showOfflineRules = !showOfflineRules },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("offline_rules_info_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "নিয়মাবলী",
                            tint = if (showOfflineRules) BazarTheme.colors.pr else BazarTheme.colors.mu,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (showOfflineRules) {
                    Text(
                        text = "• সকালে ১টি খাবার · দুপুরে ভাত + ১টি ভাজি + (মাংস / মাছ+তরকারি / ডিম+নিরামিষ তরকারি)\n" +
                            "• ভর্তার দিনে: ২টি ভিন্ন ভর্তা + ডাল রান্না, এবং রাতে ১টি নিরামিষ তরকারি (অন্য দিনে রাতের খাবার নেই)\n" +
                            "• পরপর দুই দিন একই খাবার এবং মাছ, মাংস, ডিম বা ভর্তার দিন নয় · মাংসের দিনে চামড়া ভাজি নয়",
                        color = BazarTheme.colors.mu,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
fun OfflineMealListContent(
    selectedFoodCount: Int,
    settings: OfflineGeneratorSettings,
    state: OfflinePlannerUiState,
    onRevalidate: () -> Unit,
    onReset: () -> Unit,
    onSelectWeekIndex: (Int) -> Unit,
    onSaveToMonthlyPlan: () -> Unit,
    onOpenGroceryForSavedPlan: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var pendingExportText by remember { mutableStateOf("") }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && pendingExportText.isNotEmpty()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingExportText.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "JSON ফাইল সংরক্ষিত হয়েছে।", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "ফাইল সংরক্ষণ করা যায়নি।", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null && pendingExportText.isNotEmpty()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingExportText.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "CSV ফাইল সংরক্ষিত হয়েছে।", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "ফাইল সংরক্ষণ করা যায়নি।", Toast.LENGTH_SHORT).show()
            }
        }
    }

    var showStatusBanner by remember(state.statusMessage, state.isGenerating, state.errorMessage) {
        mutableStateOf(!state.isGenerating && state.errorMessage == null && !state.statusMessage.isNullOrBlank())
    }
    LaunchedEffect(state.statusMessage, state.isGenerating, state.errorMessage) {
        if (!state.isGenerating && state.errorMessage == null && !state.statusMessage.isNullOrBlank()) {
            showStatusBanner = true
            delay(3_000L)
            showStatusBanner = false
        } else {
            showStatusBanner = false
        }
    }

    var showSavedBanner by remember(state.savedMessage) {
        mutableStateOf(!state.savedMessage.isNullOrBlank())
    }
    LaunchedEffect(state.savedMessage) {
        if (!state.savedMessage.isNullOrBlank()) {
            showSavedBanner = true
            delay(3_000L)
            showSavedBanner = false
        } else {
            showSavedBanner = false
        }
    }

    var isMealListExpanded by remember(state.plan) { mutableStateOf(false) }
    var isValidationReportExpanded by remember(state.plan) { mutableStateOf(false) }
    LaunchedEffect(state.isGenerating) {
        if (state.isGenerating) {
            isMealListExpanded = false
            isValidationReportExpanded = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Stats Row
        OfflineStatsRow(
            selectedFoodCount = selectedFoodCount,
            plan = state.plan
        )

        // Warnings / Status / Saved Messages
        state.warnings.forEach { warn ->
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = BazarTheme.colors.ac.copy(alpha = 0.14f)
            ) {
                Text(
                    text = "⚠ $warn",
                    color = BazarTheme.colors.tx,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        AnimatedVisibility(visible = showStatusBanner && !state.statusMessage.isNullOrBlank()) {
            AppCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offline_status_banner"),
                backgroundColor = BazarTheme.colors.pr2
            ) {
                Text(
                    text = state.statusMessage.orEmpty(),
                    color = BazarTheme.colors.pr,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        AnimatedVisibility(visible = showSavedBanner && !state.savedMessage.isNullOrBlank()) {
            AppCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offline_saved_banner"),
                backgroundColor = BazarTheme.colors.pr2
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = state.savedMessage.orEmpty(),
                        color = BazarTheme.colors.pr,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (onOpenGroceryForSavedPlan != null) {
                        OutlinedButton(
                            onClick = onOpenGroceryForSavedPlan,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text("গ্রোসারি ফর্দ দেখুন", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (state.plan.isNotEmpty()) {
            // Save to Monthly Plan + Export/Share + Validate/Reset Bar
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onSaveToMonthlyPlan,
                        enabled = !state.isSavedToMonthlyPlan && !state.isSavingToMonth,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BazarTheme.colors.pr,
                            contentColor = Color.White,
                            disabledContainerColor = BazarTheme.colors.pr2,
                            disabledContentColor = BazarTheme.colors.pr
                        ),
                        border = if (state.isSavedToMonthlyPlan) BorderStroke(1.dp, BazarTheme.colors.pr) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("offline_save_to_month_btn")
                    ) {
                        when {
                            state.isSavingToMonth -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = BazarTheme.colors.pr
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("সংরক্ষণ করা হচ্ছে...", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            state.isSavedToMonthlyPlan -> {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("মাসের প্ল্যানে সেভ করা হয়েছে ✓", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            else -> {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("মাসের প্ল্যানে সেভ করুন (ফর্দের জন্য)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                pendingExportText = OfflineMealExporter.toJson(state.plan)
                                jsonExportLauncher.launch("meal-plan-${state.plan.first().date}.json")
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("offline_export_json_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("JSON", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = {
                                pendingExportText = OfflineMealExporter.toCsv(state.plan)
                                csvExportLauncher.launch("meal-plan-${state.plan.first().date}.csv")
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("offline_export_csv_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("CSV", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = {
                                val text = OfflineMealExporter.toShareText(state.plan)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "মিল প্ল্যান")
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "মিল প্ল্যান শেয়ার করুন"))
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("offline_share_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Share", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRevalidate,
                            enabled = state.plan.isNotEmpty() && !state.isGenerating,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("offline_revalidate_btn")
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("আবার Validate", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onReset,
                            enabled = !state.isGenerating,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("offline_reset_btn")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Reset Plan", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { isMealListExpanded = !isMealListExpanded },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isMealListExpanded) BazarTheme.colors.pr2 else BazarTheme.colors.card,
                    contentColor = if (isMealListExpanded) BazarTheme.colors.pr else BazarTheme.colors.tx
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isMealListExpanded) BazarTheme.colors.pr else BazarTheme.colors.bd
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("offline_meal_list_toggle_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.RestaurantMenu,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = if (isMealListExpanded) {
                        "মিল লিস্ট লুকান (${BengaliFormatter.toBengaliDigits(state.plan.size.toString())} দিন)"
                    } else {
                        "মিল লিস্ট দেখুন (${BengaliFormatter.toBengaliDigits(state.plan.size.toString())} দিন)"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.weight(1f))
                Icon(
                    imageVector = if (isMealListExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isMealListExpanded) "সংকুচিত করুন" else "প্রসারিত করুন",
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = isMealListExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OfflineColorLegend()

                    OfflineWeekSwitcherAndCards(
                        plan = state.plan,
                        dalMin = settings.dalMin,
                        selectedWeekIndex = state.selectedWeekIndex,
                        onSelectWeekIndex = onSelectWeekIndex
                    )
                }
            }

            state.report?.let { rep ->
                val isReportValid = rep.isValid
                OutlinedButton(
                    onClick = { isValidationReportExpanded = !isValidationReportExpanded },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = when {
                            isValidationReportExpanded && isReportValid -> BazarTheme.colors.pr2
                            isValidationReportExpanded && !isReportValid -> BazarTheme.colors.deleteBg
                            else -> BazarTheme.colors.card
                        },
                        contentColor = if (isReportValid) BazarTheme.colors.tx else BazarTheme.colors.rd
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = when {
                            isValidationReportExpanded && isReportValid -> BazarTheme.colors.pr
                            !isReportValid -> BazarTheme.colors.rd
                            else -> BazarTheme.colors.bd
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("offline_validation_toggle_btn")
                ) {
                    Icon(
                        imageVector = if (isReportValid) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isReportValid) BazarTheme.colors.pr else BazarTheme.colors.rd,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = if (isValidationReportExpanded) {
                            "ভ্যালিডেশন স্ট্যাটাস লুকান"
                        } else if (isReportValid) {
                            "ভ্যালিডেশন স্ট্যাটাস দেখুন (সব পাস)"
                        } else {
                            "ভ্যালিডেশন স্ট্যাটাস দেখুন (${BengaliFormatter.toBengaliDigits(rep.errors.size.toString())}টি ত্রুটি)"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(
                        imageVector = if (isValidationReportExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isValidationReportExpanded) "সংকুচিত করুন" else "প্রসারিত করুন",
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(visible = isValidationReportExpanded) {
                    OfflineValidationReportCard(
                        report = rep,
                        dalMin = settings.dalMin
                    )
                }
            }
        }
    }
}

internal fun formatOfflineWeekDropdownLabel(range: WeekRange): String {
    val ord = when (range.weekNumber) {
        1 -> "১ম"
        2 -> "২য়"
        3 -> "৩য়"
        4 -> "৪র্থ"
        5 -> "৫ম"
        else -> "${BengaliFormatter.toBengaliDigits(range.weekNumber.toString())}ম"
    }
    val startDay = range.startDate.split("-").lastOrNull()?.toIntOrNull() ?: 1
    val endDay = range.endDate.split("-").lastOrNull()?.toIntOrNull() ?: startDay
    val sDayBn = BengaliFormatter.toBengaliDigits(startDay.toString())
    val eDayBn = BengaliFormatter.toBengaliDigits(endDay.toString())
    return "$ord সপ্তাহ ($sDayBn-$eDayBn তারিখ)"
}
