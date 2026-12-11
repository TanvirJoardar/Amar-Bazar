package com.example.meal.ui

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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.MealPlanDayEntity
import com.example.meal.data.model.MealPlanEntity
import com.example.meal.domain.MealCalendarHelper
import com.example.ui.components.AppCard
import com.example.ui.theme.BazarTheme

enum class MealPlannerMode(val label: String) {
    OFFLINE("অফলাইন প্ল্যানার"),
    AI("AI প্ল্যানার")
}

@Composable
fun MealPlanScreen(
    selectedMonth: Int,
    selectedYear: Int,
    allSavedPlans: List<MealPlanEntity>,
    currentPlan: MealPlanEntity?,
    planDays: List<MealPlanDayEntity>,
    foods: List<FoodItemEntity>,
    aiConfig: AiConfigurationEntity?,
    generationState: MealGenerationUiState,
    offlineSettings: OfflineGeneratorSettings = OfflineGeneratorSettings(),
    offlineState: OfflinePlannerUiState = OfflinePlannerUiState(),
    initialPlannerMode: MealPlannerMode = MealPlannerMode.OFFLINE,
    onSelectMonthYear: (Int, Int) -> Unit,
    onGenerateMonthlyPlan: (preserveLocked: Boolean) -> Unit,
    onDeletePlan: () -> Unit,
    onKeepPendingPlan: () -> Unit,
    onDiscardPendingPlan: () -> Unit,
    onRetryFixPendingPlan: () -> Unit,
    onRegeneratePendingDay: (String) -> Unit = {},
    onAcceptPendingDay: (String) -> Unit = {},
    onClearMessages: () -> Unit,
    onNavigateToAiConfig: () -> Unit,
    onNavigateToMealList: (MealListTab) -> Unit = {},
    onUpdateOfflineSettings: (OfflineGeneratorSettings) -> Unit = {},
    onGenerateOfflinePlan: (OfflineGeneratorSettings) -> Unit = {},
    onCancelOfflineGeneration: () -> Unit = {},
    onResetOfflinePlan: () -> Unit = {}
) {
    var plannerMode by remember(initialPlannerMode) { mutableStateOf(initialPlannerMode) }
    var showOverwriteDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(generationState.isGenerating, generationState.pendingReview) {
        if (generationState.isGenerating || generationState.pendingReview != null) {
            plannerMode = MealPlannerMode.AI
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onCancelOfflineGeneration()
        }
    }

    val selectedFoodsCount = remember(foods) { foods.count { it.isActive } }
    val foodMap = remember(foods) { foods.associateBy { it.id } }
    val monthKey = String.format("%04d-%02d", selectedYear, selectedMonth)
    val isAiVerified = aiConfig?.lastConnectionStatus == AiConnectionStatus.VERIFIED
    val invalidDaysCount = remember(planDays) {
        planDays.count { it.validationStatus != DayValidationStatus.VALID }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Mode Switcher: Offline Planner vs AI Planner
        item(key = "planner_mode_switcher") {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MealPlannerMode.entries.forEach { mode ->
                        FilterChip(
                            selected = plannerMode == mode,
                            onClick = { plannerMode = mode },
                            label = {
                                Text(
                                    text = mode.label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BazarTheme.colors.pr,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("planner_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (plannerMode == MealPlannerMode.OFFLINE) {
            item(key = "offline_planner_controls_only") {
                OfflineMealPlannerControlsSection(
                    selectedFoodCount = selectedFoodsCount,
                    settings = offlineSettings,
                    state = offlineState,
                    showExistingPlanShortcut = true,
                    onUpdateSettings = onUpdateOfflineSettings,
                    onGenerate = onGenerateOfflinePlan,
                    onCancelGeneration = onCancelOfflineGeneration,
                    onReset = onResetOfflinePlan,
                    onOpenMealList = { onNavigateToMealList(MealListTab.OFFLINE) }
                )
            }
        } else {
            // AI Month Selector + Generate / Delete Controls
            item(key = "ai_planner_controls") {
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

                        if (allSavedPlans.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                allSavedPlans.forEach { p ->
                                    val key = String.format("%04d-%02d", p.year, p.month)
                                    val isCurrent = p.month == selectedMonth && p.year == selectedYear
                                    FilterChip(
                                        selected = isCurrent,
                                        onClick = { onSelectMonthYear(p.month, p.year) },
                                        label = { Text(BengaliFormatter.formatMonthLabel(key), fontSize = 11.sp) }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (!isAiVerified) {
                                        onNavigateToAiConfig()
                                    } else if (currentPlan != null && planDays.isNotEmpty()) {
                                        showOverwriteDialog = true
                                    } else {
                                        onGenerateMonthlyPlan(true)
                                    }
                                },
                                enabled = !generationState.isGenerating,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BazarTheme.colors.pr, contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("generate_monthly_plan_btn")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = when {
                                        !isAiVerified -> "আগে AI যাচাই করুন"
                                        currentPlan != null -> "পুরো মাস পুনরায় তৈরি"
                                        else -> "AI দিয়ে প্ল্যান তৈরি"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }

                            if (currentPlan != null) {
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

            // Generation Progress / Validation / API Errors Banner
            if (generationState.isGenerating || generationState.errorMessage != null || generationState.lastSuccessMessage != null) {
                item(key = "ai_generation_status") {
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
                                generationState.rawResponsePreview?.let { raw ->
                                    Text(
                                        text = raw,
                                        color = BazarTheme.colors.mu,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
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

            // Pending AI Review Preview Mode (Only when rule violations require user review)
            val pendingReview = generationState.pendingReview
            if (pendingReview != null) {
                item(key = "pending_review_decision") {
                    MealPlanReviewDecisionCard(
                        review = pendingReview,
                        isGenerating = generationState.isGenerating,
                        onKeepPlan = onKeepPendingPlan,
                        onDiscardPlan = onDiscardPendingPlan,
                        onRetryFixWithAi = onRetryFixPendingPlan
                    )
                }
                items(pendingReview.days, key = { "preview_${it.date}" }) { pDay ->
                    val hasFeedbackForDay = generationState.dayFeedbackDate == pDay.date
                    val isAccepted = pDay.date in pendingReview.acceptedDates
                    ParsedDayPreviewCard(
                        day = pDay,
                        dayErrors = pendingReview.validationResult.dayErrors[pDay.date].orEmpty(),
                        foodMap = foodMap,
                        isAccepted = isAccepted,
                        isRegeneratingThisDay = generationState.isGenerating && generationState.regeneratingDate == pDay.date,
                        isBusy = generationState.isGenerating,
                        progressMessage = generationState.progressMessage,
                        dayFeedbackMessage = if (hasFeedbackForDay) generationState.dayFeedbackMessage else null,
                        dayFeedbackIsError = if (hasFeedbackForDay) generationState.dayFeedbackIsError else false,
                        dayFeedbackRawResponse = if (hasFeedbackForDay) generationState.dayFeedbackRawResponse else null,
                        onDismissFeedback = onClearMessages,
                        onRegenerateDay = { onRegeneratePendingDay(pDay.date) },
                        onAcceptDay = { onAcceptPendingDay(pDay.date) }
                    )
                }
            } else if (planDays.isNotEmpty()) {
                item(key = "saved_plan_summary_shortcut") {
                    AppCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_saved_plan_summary_card")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "এই মাসের ${BengaliFormatter.toBengaliDigits(planDays.size.toString())} দিনের মিল প্ল্যান সংরক্ষিত আছে",
                                color = BazarTheme.colors.tx,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = if (invalidDaysCount == 0) {
                                    "সব দিনের নিয়ম সঠিক আছে। সম্পূর্ণ তালিকা দেখতে নিচের বাটনে চাপ দিন।"
                                } else {
                                    "${BengaliFormatter.toBengaliDigits(invalidDaysCount.toString())} দিনে নিয়ম ভঙ্গ রয়েছে। মিল লিস্ট থেকে সম্পাদনা বা রিজেনারেট করতে পারবেন।"
                                },
                                color = if (invalidDaysCount == 0) BazarTheme.colors.pr else BazarTheme.colors.rd,
                                fontSize = 12.sp
                            )
                            OutlinedButton(
                                onClick = { onNavigateToMealList(MealListTab.SAVED_MONTHLY) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ai_view_saved_meal_list_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RestaurantMenu,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("সংরক্ষিত মিল লিস্ট দেখুন", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            } else if (!generationState.isGenerating) {
                item(key = "ai_planner_empty") {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "এই মাসের কোনো মিল প্ল্যান সংরক্ষিত নেই",
                                color = BazarTheme.colors.tx,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "উপরের 'AI দিয়ে প্ল্যান তৈরি' বাটনে চাপ দিয়ে পুরো মাসের নিয়ম-সম্মত খাবার পরিকল্পনা তৈরি করুন।",
                                color = BazarTheme.colors.mu,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showOverwriteDialog) {
        AlertDialog(
            onDismissRequest = { showOverwriteDialog = false },
            containerColor = BazarTheme.colors.card,
            title = { Text("বিদ্যমান প্ল্যান প্রতিস্থাপন করবেন?", fontWeight = FontWeight.Bold) },
            text = {
                Text("এই মাসের সংরক্ষিত মিল প্ল্যান রয়েছে। লক করা বেলাগুলো অপরিবর্তিত রেখে নতুন করে তৈরি করবেন নাকি সব বদলাবেন?")
            },
            confirmButton = {
                TextButton(onClick = {
                    showOverwriteDialog = false
                    onGenerateMonthlyPlan(true)
                }) {
                    Text("লক রেখে তৈরি করুন", color = BazarTheme.colors.pr, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showOverwriteDialog = false
                        onGenerateMonthlyPlan(false)
                    }) {
                        Text("সব নতুন", color = BazarTheme.colors.rd)
                    }
                    TextButton(onClick = { showOverwriteDialog = false }) {
                        Text("বাতিল", color = BazarTheme.colors.mu)
                    }
                }
            }
        )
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
}
