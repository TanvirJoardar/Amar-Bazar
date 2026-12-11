package com.example.meal.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.OfflineGeneratorSettings
import com.example.domain.BengaliFormatter
import com.example.meal.data.model.AiConfigurationEntity
import com.example.meal.data.model.AiConnectionStatus
import com.example.meal.data.model.DayValidationStatus
import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.MealPlanDayEntity
import com.example.meal.data.model.MealPlanEntity
import com.example.meal.data.model.MealPlanSource
import com.example.meal.domain.MealCalendarHelper
import com.example.meal.domain.MealJsonCodec
import com.example.ui.components.AppCard
import com.example.ui.components.AppChip
import com.example.ui.theme.BazarTheme

enum class MealListTab(val label: String) {
    OFFLINE("অফলাইন তালিকা"),
    SAVED_MONTHLY("মাসিক সংরক্ষিত তালিকা")
}

@Composable
fun MealListScreen(
    activeTab: MealListTab,
    onSelectTab: (MealListTab) -> Unit,
    selectedMonth: Int,
    selectedYear: Int,
    allSavedPlans: List<MealPlanEntity>,
    currentPlan: MealPlanEntity?,
    planDays: List<MealPlanDayEntity>,
    categories: List<FoodCategoryEntity>,
    foods: List<FoodItemEntity>,
    aiConfig: AiConfigurationEntity?,
    generationState: MealGenerationUiState,
    offlineSettings: OfflineGeneratorSettings,
    offlineState: OfflinePlannerUiState,
    onSelectMonthYear: (Int, Int) -> Unit,
    onRegenerateWeek: (Int) -> Unit,
    onUpdateDayManual: (MealPlanDayEntity) -> Unit,
    onDeletePlan: () -> Unit,
    onRegenerateSavedDay: (String) -> Unit,
    onAcceptSavedDay: (MealPlanDayEntity) -> Unit = {},
    onClearMessages: () -> Unit,
    onOpenGroceryForWeek: (Int) -> Unit,
    onRevalidateOfflinePlan: () -> Unit,
    onResetOfflinePlan: () -> Unit,
    onSelectOfflineWeek: (Int) -> Unit,
    onSaveOfflinePlanToMonthlyDb: () -> Unit,
    onOpenPlanner: (MealPlannerMode) -> Unit
) {
    var isFullMonthView by remember { mutableStateOf(false) }
    var selectedWeek by remember(selectedMonth, selectedYear) {
        mutableStateOf(MealCalendarHelper.defaultWeekForMonth(selectedMonth, selectedYear))
    }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var dayToEdit by remember { mutableStateOf<MealPlanDayEntity?>(null) }

    val weekRanges = remember(selectedMonth, selectedYear) {
        MealCalendarHelper.weekRangesForMonth(selectedMonth, selectedYear)
    }
    if (selectedWeek > weekRanges.size) selectedWeek = 1

    val selectedFoodsCount = remember(foods) { foods.count { it.isActive } }
    val foodMap = remember(foods) { foods.associateBy { it.id } }
    val monthKey = String.format("%04d-%02d", selectedYear, selectedMonth)
    val isAiVerified = aiConfig?.lastConnectionStatus == AiConnectionStatus.VERIFIED
    val isAiPlan = currentPlan?.source != MealPlanSource.OFFLINE

    val visibleDays = remember(planDays, isFullMonthView, selectedWeek) {
        if (isFullMonthView) planDays else planDays.filter { it.weekNumber == selectedWeek }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
    ) {
        // Tab Switcher: Offline Meal List vs Saved Monthly List (pinned above list)
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val offlineCount = offlineState.plan.size
                val savedCount = planDays.size
                FilterChip(
                    selected = activeTab == MealListTab.OFFLINE,
                    onClick = { onSelectTab(MealListTab.OFFLINE) },
                    label = {
                        val suffix = if (offlineCount > 0) " (${BengaliFormatter.toBengaliDigits(offlineCount.toString())})" else ""
                        Text(
                            text = "${MealListTab.OFFLINE.label}$suffix",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BazarTheme.colors.pr,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("meal_list_tab_offline")
                )
                FilterChip(
                    selected = activeTab == MealListTab.SAVED_MONTHLY,
                    onClick = { onSelectTab(MealListTab.SAVED_MONTHLY) },
                    label = {
                        val suffix = if (savedCount > 0) " (${BengaliFormatter.toBengaliDigits(savedCount.toString())})" else ""
                        Text(
                            text = "${MealListTab.SAVED_MONTHLY.label}$suffix",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BazarTheme.colors.pr,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("meal_list_tab_saved")
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activeTab == MealListTab.OFFLINE) {
            if (offlineState.plan.isEmpty()) {
                item(key = "offline_list_empty") {
                    AppCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("meal_list_offline_empty")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestaurantMenu,
                                contentDescription = null,
                                tint = BazarTheme.colors.pr,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "এখনো কোনো অফলাইন মিল লিস্ট তৈরি হয়নি",
                                color = BazarTheme.colors.tx,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "মিল প্ল্যান তৈরি সেকশন থেকে অফলাইন প্ল্যান তৈরি করলে এখানে স্বয়ংক্রিয়ভাবে তালিকা দেখাবে।",
                                color = BazarTheme.colors.mu,
                                fontSize = 12.sp
                            )
                            Button(
                                onClick = { onOpenPlanner(MealPlannerMode.OFFLINE) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BazarTheme.colors.pr,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("meal_list_goto_offline_planner_btn")
                            ) {
                                Text("অফলাইন প্ল্যানার খুলুন", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                item(key = "offline_list_content") {
                    OfflineMealListContent(
                        selectedFoodCount = selectedFoodsCount,
                        settings = offlineSettings,
                        state = offlineState,
                        onRevalidate = onRevalidateOfflinePlan,
                        onReset = onResetOfflinePlan,
                        onSelectWeekIndex = onSelectOfflineWeek,
                        onSaveToMonthlyPlan = onSaveOfflinePlanToMonthlyDb,
                        onOpenGroceryForSavedPlan = {
                            onOpenGroceryForWeek(
                                MealCalendarHelper.defaultWeekForMonth(selectedMonth, selectedYear)
                            )
                        }
                    )
                }
            }
        } else {
            // Month Selector + Saved Plans Strip
            item(key = "saved_list_month_card") {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    val (pm, py) = MealCalendarHelper.previousMonthAndYear(selectedMonth, selectedYear)
                                    onSelectMonthYear(pm, py)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "আগের মাস")
                            }
                            Text(
                                text = BengaliFormatter.formatMonthLabel(monthKey),
                                color = BazarTheme.colors.tx,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = {
                                    val nm = if (selectedMonth == 12) 1 else selectedMonth + 1
                                    val ny = if (selectedMonth == 12) selectedYear + 1 else selectedYear
                                    onSelectMonthYear(nm, ny)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "পরের মাস")
                            }
                        }

                        if (currentPlan != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onOpenPlanner(MealPlannerMode.AI) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("নতুন প্ল্যান তৈরি", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                IconButton(
                                    onClick = { showDeleteConfirmDialog = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_meal_plan_btn")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "প্ল্যান মুছুন", tint = BazarTheme.colors.rd)
                                }
                            }
                        }
                    }
                }
            }

            if (generationState.isGenerating || generationState.errorMessage != null || generationState.lastSuccessMessage != null) {
                item(key = "saved_list_status") {
                    val isErr = generationState.errorMessage != null
                    AppCard(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = when {
                            generationState.isGenerating -> BazarTheme.colors.pr2
                            isErr -> BazarTheme.colors.deleteBg
                            else -> BazarTheme.colors.pr2
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (generationState.isGenerating) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = generationState.progressMessage,
                                        color = BazarTheme.colors.pr,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }
                            } else if (isErr) {
                                Text(
                                    text = generationState.errorMessage.orEmpty(),
                                    color = BazarTheme.colors.rd,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                generationState.validationErrors.take(8).forEach { err ->
                                    Text("• $err", color = BazarTheme.colors.tx, fontSize = 12.sp)
                                }
                                TextButton(onClick = onClearMessages) {
                                    Text("বন্ধ করুন", color = BazarTheme.colors.rd)
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = generationState.lastSuccessMessage.orEmpty(),
                                        color = BazarTheme.colors.pr,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onClearMessages) {
                                        Text("ঠিক আছে", color = BazarTheme.colors.pr)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (planDays.isNotEmpty()) {
                item(key = "saved_list_week_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !isFullMonthView,
                                onClick = { isFullMonthView = false },
                                label = { Text("সাপ্তাহিক ভিউ", fontSize = 12.sp) },
                                modifier = Modifier.testTag("meal_weekly_view_tab")
                            )
                            FilterChip(
                                selected = isFullMonthView,
                                onClick = { isFullMonthView = true },
                                label = { Text("সম্পূর্ণ মাস (${BengaliFormatter.toBengaliDigits(planDays.size.toString())} দিন)", fontSize = 12.sp) },
                                modifier = Modifier.testTag("meal_monthly_view_tab")
                            )
                        }

                        if (!isFullMonthView) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                weekRanges.forEach { w ->
                                    val startDay = w.startDate.takeLast(2).toIntOrNull() ?: 1
                                    val endDay = w.endDate.takeLast(2).toIntOrNull() ?: 7
                                    FilterChip(
                                        selected = selectedWeek == w.weekNumber,
                                        onClick = { selectedWeek = w.weekNumber },
                                        label = {
                                            Text(
                                                "সপ্তাহ ${BengaliFormatter.toBengaliDigits(w.weekNumber.toString())} (${BengaliFormatter.toBengaliDigits(startDay.toString())}-${BengaliFormatter.toBengaliDigits(endDay.toString())})",
                                                fontSize = 11.sp
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BazarTheme.colors.pr2,
                                            selectedLabelColor = BazarTheme.colors.pr
                                        )
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isAiPlan) {
                                    OutlinedButton(
                                        onClick = { onRegenerateWeek(selectedWeek) },
                                        enabled = !generationState.isGenerating && isAiVerified,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("regenerate_week_btn")
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text("সপ্তাহ ${BengaliFormatter.toBengaliDigits(selectedWeek.toString())} রিজেনারেট", fontSize = 12.sp)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onOpenGroceryForWeek(selectedWeek) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("এই সপ্তাহের ফর্দ", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                items(visibleDays, key = { it.id }) { day ->
                    val hasFeedbackForDay = generationState.dayFeedbackDate == day.date
                    MealDayCard(
                        day = day,
                        foodMap = foodMap,
                        isAiPlan = isAiPlan,
                        isRegeneratingThisDay = generationState.isGenerating && generationState.regeneratingDate == day.date,
                        isBusy = generationState.isGenerating,
                        progressMessage = generationState.progressMessage,
                        dayFeedbackMessage = if (hasFeedbackForDay) generationState.dayFeedbackMessage else null,
                        dayFeedbackIsError = if (hasFeedbackForDay) generationState.dayFeedbackIsError else false,
                        dayFeedbackRawResponse = if (hasFeedbackForDay) generationState.dayFeedbackRawResponse else null,
                        onDismissFeedback = onClearMessages,
                        onRegenerateDay = { onRegenerateSavedDay(day.date) },
                        onAcceptDay = { onAcceptSavedDay(day) },
                        onToggleBreakfastLock = { onUpdateDayManual(day.copy(breakfastLocked = !day.breakfastLocked)) },
                        onToggleLunchLock = { onUpdateDayManual(day.copy(lunchLocked = !day.lunchLocked)) },
                        onToggleDinnerLock = { onUpdateDayManual(day.copy(dinnerLocked = !day.dinnerLocked)) },
                        onEditDay = { dayToEdit = day }
                    )
                }
            } else {
                item(key = "saved_list_empty") {
                    AppCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("meal_list_saved_empty")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "এই মাসের কোনো মিল প্ল্যান সংরক্ষিত নেই",
                                color = BazarTheme.colors.tx,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "অফলাইন প্ল্যানার বা AI দিয়ে প্ল্যান তৈরি করে সেভ করলে এখানে তালিকা দেখাবে।",
                                color = BazarTheme.colors.mu,
                                fontSize = 12.sp
                            )
                            Button(
                                onClick = { onOpenPlanner(MealPlannerMode.OFFLINE) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BazarTheme.colors.pr,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("meal_list_goto_planner_btn")
                            ) {
                                Text("মিল প্ল্যান তৈরি করুন", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = BazarTheme.colors.card,
            title = { Text("মিল প্ল্যান মুছবেন?", fontWeight = FontWeight.Bold) },
            text = { Text("${BengaliFormatter.formatMonthLabel(monthKey)}-এর মিল প্ল্যান ও সংশ্লিষ্ট গ্রোসারি তালিকা মুছে যাবে।") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirmDialog = false
                    onDeletePlan()
                }) {
                    Text("মুছে ফেলুন", color = BazarTheme.colors.rd, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("বাতিল")
                }
            }
        )
    }

    dayToEdit?.let { d ->
        MealDayEditSheet(
            day = d,
            categories = categories,
            foods = foods,
            onDismiss = { dayToEdit = null },
            onSave = { updated ->
                onUpdateDayManual(updated)
                dayToEdit = null
            }
        )
    }
}

@Composable
private fun MealDayCard(
    day: MealPlanDayEntity,
    foodMap: Map<Long, FoodItemEntity>,
    isAiPlan: Boolean = true,
    isRegeneratingThisDay: Boolean,
    isBusy: Boolean,
    progressMessage: String? = null,
    dayFeedbackMessage: String? = null,
    dayFeedbackIsError: Boolean = false,
    dayFeedbackRawResponse: String? = null,
    onDismissFeedback: () -> Unit = {},
    onRegenerateDay: () -> Unit,
    onAcceptDay: () -> Unit = {},
    onToggleBreakfastLock: () -> Unit,
    onToggleLunchLock: () -> Unit,
    onToggleDinnerLock: () -> Unit,
    onEditDay: () -> Unit
) {
    val isBhortaDay = day.mealType == "bhorta_day"
    val isAccepted = day.validationStatus == DayValidationStatus.ACCEPTED
    val dayErrors = remember(day.validationErrorsJson) {
        MealJsonCodec.decodeStringList(day.validationErrorsJson)
    }
    val hasErrors = dayErrors.isNotEmpty()
    val isValid = day.validationStatus == DayValidationStatus.VALID || isAccepted
    var showAcceptedErrors by remember(day.date, isAccepted) { mutableStateOf(false) }

    fun resolveNames(json: String): String {
        val names = MealJsonCodec.decodeIdList(json).mapNotNull { foodMap[it]?.name }
        return if (names.isEmpty()) "—" else names.joinToString(", ")
    }

    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_meal_day_card_${day.date}"),
        borderColor = if (isValid) BazarTheme.colors.bd else BazarTheme.colors.rd
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${day.dayName} • ${day.date}",
                        color = BazarTheme.colors.tx,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    if (isBhortaDay) {
                        Text(
                            text = "বিশেষ ভর্তা দিবস",
                            color = BazarTheme.colors.pr,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (!isValid && isAiPlan) {
                    IconButton(
                        onClick = onRegenerateDay,
                        enabled = !isBusy,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("regenerate_saved_day_btn_${day.date}")
                    ) {
                        if (isRegeneratingThisDay) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = BazarTheme.colors.rd
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "${day.date} পুনরায় তৈরি করুন",
                                tint = BazarTheme.colors.rd,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (!isValid || isAccepted) {
                    IconButton(
                        onClick = onAcceptDay,
                        enabled = !isBusy,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("accept_saved_day_btn_${day.date}")
                    ) {
                        Icon(
                            imageVector = if (isAccepted) Icons.Default.CheckCircle else Icons.Outlined.CheckCircle,
                            contentDescription = if (isAccepted) {
                                "${day.date} গ্রহণ বাতিল করুন"
                            } else {
                                "${day.date} ত্রুটিসহ গ্রহণ করুন"
                            },
                            tint = BazarTheme.colors.pr,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                AppChip(
                    text = when {
                        isAccepted -> "গৃহীত"
                        isValid -> "সঠিক"
                        else -> "ত্রুটি"
                    },
                    backgroundColor = if (isValid) BazarTheme.colors.pr2 else BazarTheme.colors.deleteBg,
                    textColor = if (isValid) BazarTheme.colors.pr else BazarTheme.colors.rd
                )
                if (isAccepted && hasErrors) {
                    IconButton(
                        onClick = { showAcceptedErrors = !showAcceptedErrors },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("toggle_error_saved_day_btn_${day.date}")
                    ) {
                        Icon(
                            imageVector = if (showAcceptedErrors) Icons.Default.Error else Icons.Default.ErrorOutline,
                            contentDescription = if (showAcceptedErrors) {
                                "${day.date} ত্রুটি বার্তা লুকান"
                            } else {
                                "${day.date} ত্রুটি বার্তা দেখুন"
                            },
                            tint = BazarTheme.colors.rd,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(onClick = onEditDay, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "দিন সম্পাদনা", tint = BazarTheme.colors.mu, modifier = Modifier.size(18.dp))
                }
            }

            HorizontalDivider(color = BazarTheme.colors.bd.copy(alpha = 0.6f))

            MealSlotRow(
                label = "সকাল",
                summary = resolveNames(day.breakfastItemIdsJson),
                locked = day.breakfastLocked,
                onToggleLock = onToggleBreakfastLock
            )

            val lunchSummary = buildString {
                if (isBhortaDay) {
                    append("ভর্তা: ")
                    append(resolveNames(day.lunchBhortaIdsJson))
                    if (day.lunchDalIncluded) append(" + ডাল")
                } else {
                    append(resolveNames(day.lunchVegetableIdsJson))
                    append(" + ")
                    append(resolveNames(day.lunchCurryIdsJson))
                    if (day.lunchDalIncluded) append(" + ডাল")
                }
                val salad = resolveNames(day.lunchSaladIdsJson)
                if (salad != "—") append(" + $salad")
                val extra = resolveNames(day.lunchExtraIdsJson)
                if (extra != "—") append(" + $extra")
            }
            MealSlotRow(
                label = "দুপুর",
                summary = lunchSummary,
                locked = day.lunchLocked,
                onToggleLock = onToggleLunchLock
            )

            val dinnerIds = remember(day.dinnerItemIdsJson) { MealJsonCodec.decodeIdList(day.dinnerItemIdsJson) }
            val dinnerSummary = when {
                dinnerIds.isNotEmpty() -> resolveNames(day.dinnerItemIdsJson)
                isBhortaDay -> "নিরামিষ তরকারি বাকি"
                else -> "নেই (সাধারণ দিন)"
            }
            MealSlotRow(
                label = "রাত",
                summary = dinnerSummary,
                locked = day.dinnerLocked,
                onToggleLock = onToggleDinnerLock
            )

            val showErrorBox = hasErrors && (!isAccepted || showAcceptedErrors)
            AnimatedVisibility(visible = showErrorBox) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BazarTheme.colors.deleteBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("saved_day_error_box_${day.date}")
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        dayErrors.forEach { err ->
                            Text("⚠ $err", color = BazarTheme.colors.rd, fontSize = 11.sp)
                        }
                    }
                }
            }

            if (isRegeneratingThisDay) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BazarTheme.colors.pr2,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = BazarTheme.colors.pr
                        )
                        Text(
                            text = progressMessage?.takeIf { it.isNotBlank() } ?: "AI থেকে নতুন খাবার আনা হচ্ছে...",
                            color = BazarTheme.colors.pr,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else if (!dayFeedbackMessage.isNullOrBlank()) {
                SingleDayInlineFeedbackBanner(
                    date = day.date,
                    message = dayFeedbackMessage,
                    isError = dayFeedbackIsError,
                    rawResponse = dayFeedbackRawResponse,
                    onDismiss = onDismissFeedback
                )
            }
        }
    }
}

@Composable
private fun MealSlotRow(
    label: String,
    summary: String,
    locked: Boolean,
    onToggleLock: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = BazarTheme.colors.bg,
            border = BorderStroke(1.dp, BazarTheme.colors.bd)
        ) {
            Text(
                text = label,
                color = BazarTheme.colors.mu,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Text(
            text = summary,
            color = BazarTheme.colors.tx,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onToggleLock, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = if (locked) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = if (locked) "আনলক করুন" else "লক করুন",
                tint = if (locked) BazarTheme.colors.pr else BazarTheme.colors.mu,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
