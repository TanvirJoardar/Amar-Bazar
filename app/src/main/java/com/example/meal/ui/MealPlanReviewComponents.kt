package com.example.meal.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.BengaliFormatter
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.repository.PendingMealPlanReview
import com.example.meal.domain.ParsedDayPlan
import com.example.ui.components.AppCard
import com.example.ui.components.AppChip
import com.example.ui.theme.BazarTheme

@Composable
fun MealPlanReviewDecisionCard(
    review: PendingMealPlanReview,
    isGenerating: Boolean,
    onKeepPlan: () -> Unit,
    onDiscardPlan: () -> Unit,
    onRetryFixWithAi: () -> Unit
) {
    val validation = review.validationResult
    val effectiveDayErrors = remember(validation, review.acceptedDates) {
        validation.dayErrors.filterKeys { it !in review.acceptedDates }
    }
    val isValid = validation.missingDates.isEmpty() && effectiveDayErrors.isEmpty() && validation.summaryErrors.isEmpty()
    val allErrors = remember(validation, effectiveDayErrors) {
        buildList {
            if (validation.missingDates.isNotEmpty()) {
                add("অনুপস্থিত তারিখ (${validation.missingDates.size}টি): ${validation.missingDates.joinToString(", ")}")
            }
            effectiveDayErrors.toSortedMap().forEach { (date, errs) ->
                errs.forEach { err -> add("$date: $err") }
            }
            addAll(validation.summaryErrors)
        }.distinct()
    }
    var showRawJson by remember { mutableStateOf(false) }
    var showAllErrors by remember { mutableStateOf(false) }

    val borderColor = if (isValid) BazarTheme.colors.pr else BazarTheme.colors.rd
    val headerBg = if (isValid) BazarTheme.colors.pr2 else BazarTheme.colors.deleteBg
    val accentColor = if (isValid) BazarTheme.colors.pr else BazarTheme.colors.rd

    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_review_decision_card"),
        backgroundColor = headerBg,
        borderColor = borderColor,
        borderWidth = 1.5.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isValid) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isValid) {
                            "AI মিল প্ল্যান প্রস্তুত — সব নিয়ম মেনেছে ✅"
                        } else {
                            "AI মিল প্ল্যান তৈরি হয়েছে — নিয়ম ভঙ্গ আছে ⚠️"
                        },
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "${BengaliFormatter.toBengaliDigits(review.days.size.toString())} দিনের খাবার নিচে দেখুন • ভঙ্গ হওয়া দিনের সংখ্যা: ${BengaliFormatter.toBengaliDigits(effectiveDayErrors.size.toString())}",
                        color = BazarTheme.colors.tx,
                        fontSize = 12.sp
                    )
                }
            }

            if (!isValid && allErrors.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BazarTheme.colors.card,
                    border = BorderStroke(1.dp, BazarTheme.colors.rd.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val previewErrors = if (showAllErrors) allErrors else allErrors.take(5)
                        previewErrors.forEach { err ->
                            Text("• $err", color = BazarTheme.colors.tx, fontSize = 12.sp)
                        }
                        if (allErrors.size > 5) {
                            TextButton(onClick = { showAllErrors = !showAllErrors }) {
                                Text(
                                    text = if (showAllErrors) "কম দেখুন" else "আরও ${BengaliFormatter.toBengaliDigits((allErrors.size - 5).toString())}টি নিয়ম ভঙ্গ দেখুন",
                                    color = BazarTheme.colors.rd,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = if (isValid) {
                    "আপনি কি এই মিল প্ল্যানটি সংরক্ষণ করে রাখতে চান?"
                } else {
                    "নিয়ম ভঙ্গ থাকা সত্ত্বেও কি আপনি এই মিল প্ল্যানটি রাখতে চান? রাখলে পরে প্রতিটি দিন ম্যানুয়ালি ঠিক করতে পারবেন।"
                },
                color = BazarTheme.colors.tx,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onKeepPlan,
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isValid) BazarTheme.colors.pr else BazarTheme.colors.ac,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("keep_ai_plan_btn")
                ) {
                    Text(
                        text = if (isValid) "রাখুন ও সেভ করুন" else "তবুও রাখুন",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                OutlinedButton(
                    onClick = onDiscardPlan,
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("discard_ai_plan_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("বাতিল", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isValid) {
                    TextButton(
                        onClick = onRetryFixWithAi,
                        enabled = !isGenerating,
                        modifier = Modifier.testTag("retry_fix_plan_btn")
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp), tint = BazarTheme.colors.pr)
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("AI দিয়ে আবার ঠিক করুন", color = BazarTheme.colors.pr, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                } else {
                    Spacer(modifier = Modifier.size(1.dp))
                }

                TextButton(
                    onClick = { showRawJson = !showRawJson },
                    modifier = Modifier.testTag("toggle_raw_json_btn")
                ) {
                    Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(15.dp), tint = BazarTheme.colors.mu)
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(if (showRawJson) "JSON লুকান" else "AI JSON দেখুন", color = BazarTheme.colors.mu, fontSize = 12.sp)
                }
            }

            AnimatedVisibility(visible = showRawJson) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BazarTheme.colors.bg,
                    border = BorderStroke(1.dp, BazarTheme.colors.bd),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = review.rawAiJson.take(3000),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = BazarTheme.colors.mu,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ParsedDayPreviewCard(
    day: ParsedDayPlan,
    dayErrors: List<String>,
    foodMap: Map<Long, FoodItemEntity>,
    isAccepted: Boolean = false,
    isRegeneratingThisDay: Boolean = false,
    isBusy: Boolean = false,
    progressMessage: String? = null,
    dayFeedbackMessage: String? = null,
    dayFeedbackIsError: Boolean = false,
    dayFeedbackRawResponse: String? = null,
    onDismissFeedback: () -> Unit = {},
    onRegenerateDay: (() -> Unit)? = null,
    onAcceptDay: (() -> Unit)? = null
) {
    val hasErrors = dayErrors.isNotEmpty()
    val isValid = !hasErrors || isAccepted
    val isBhortaDay = day.mealType == "bhorta_day"
    var showAcceptedErrors by remember(day.date, isAccepted) { mutableStateOf(false) }

    fun resolveIds(ids: List<Long>): String {
        if (ids.isEmpty()) return "নেই (খালি)"
        return ids.joinToString(", ") { id -> foodMap[id]?.name ?: "#$id (অজানা)" }
    }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isValid) BazarTheme.colors.bd else BazarTheme.colors.rd
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        Text("বিশেষ ভর্তা দিবস", color = BazarTheme.colors.pr, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (!isValid && onRegenerateDay != null) {
                        IconButton(
                            onClick = onRegenerateDay,
                            enabled = !isBusy,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("regenerate_day_btn_${day.date}")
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
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    if ((!isValid || isAccepted) && onAcceptDay != null) {
                        IconButton(
                            onClick = onAcceptDay,
                            enabled = !isBusy,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("accept_day_btn_${day.date}")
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
                            isValid -> "নিয়ম সঠিক"
                            else -> "নিয়ম ভঙ্গ"
                        },
                        backgroundColor = if (isValid) BazarTheme.colors.pr2 else BazarTheme.colors.deleteBg,
                        textColor = if (isValid) BazarTheme.colors.pr else BazarTheme.colors.rd
                    )
                    if (isAccepted && hasErrors) {
                        IconButton(
                            onClick = { showAcceptedErrors = !showAcceptedErrors },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("toggle_error_day_btn_${day.date}")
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
                }
            }

            HorizontalDivider(color = BazarTheme.colors.bd.copy(alpha = 0.5f))

            Text("সকাল: ${resolveIds(day.breakfastItemIds)}", fontSize = 13.sp, color = BazarTheme.colors.tx)

            val lunchText = buildString {
                append("দুপুর: ")
                if (isBhortaDay) {
                    append("ভর্তা: ${resolveIds(day.lunchBhortaIds)}")
                    if (day.lunchDalIncluded) append(" + ডাল")
                } else {
                    append("${resolveIds(day.lunchVegetableIds)} + ${resolveIds(day.lunchCurryIds)}")
                    if (day.lunchDalIncluded) append(" + ডাল")
                }
                if (day.lunchSaladIds.isNotEmpty()) append(" + ${resolveIds(day.lunchSaladIds)}")
                if (day.lunchExtraIds.isNotEmpty()) append(" + ${resolveIds(day.lunchExtraIds)}")
            }
            Text(lunchText, fontSize = 13.sp, color = BazarTheme.colors.tx)

            val dinnerText = when {
                day.dinnerItemIds.isNotEmpty() -> "রাত: ${resolveIds(day.dinnerItemIds)}"
                isBhortaDay -> "রাত: নেই (ভর্তা দিবসে ১টি নিরামিষ তরকারি আবশ্যক)"
                else -> "রাত: নেই (সাধারণ দিন)"
            }
            Text(dinnerText, fontSize = 13.sp, color = BazarTheme.colors.tx)

            val showErrorBox = hasErrors && (!isAccepted || showAcceptedErrors)
            AnimatedVisibility(visible = showErrorBox) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BazarTheme.colors.deleteBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("day_error_box_${day.date}")
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("day_progress_${day.date}")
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
fun SingleDayInlineFeedbackBanner(
    date: String,
    message: String,
    isError: Boolean,
    rawResponse: String? = null,
    onDismiss: () -> Unit = {}
) {
    var showRaw by remember(date, message) { mutableStateOf(false) }
    val bgColor = if (isError) BazarTheme.colors.deleteBg else BazarTheme.colors.pr2
    val fgColor = if (isError) BazarTheme.colors.rd else BazarTheme.colors.pr

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("day_feedback_$date")
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message,
                    color = fgColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("বন্ধ", color = fgColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (!rawResponse.isNullOrBlank()) {
                TextButton(
                    onClick = { showRaw = !showRaw },
                    modifier = Modifier.height(30.dp)
                ) {
                    Text(
                        text = if (showRaw) "AI উত্তর লুকান" else "AI-এর পাঠানো উত্তর দেখুন",
                        color = BazarTheme.colors.mu,
                        fontSize = 11.sp
                    )
                }
                AnimatedVisibility(visible = showRaw) {
                    Text(
                        text = rawResponse.take(800),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = BazarTheme.colors.tx
                    )
                }
            }
        }
    }
}
