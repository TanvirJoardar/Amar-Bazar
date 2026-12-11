package com.example.meal.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.BengaliFormatter
import com.example.meal.data.model.AiConfigurationEntity
import com.example.meal.data.model.AiConnectionStatus
import com.example.meal.data.model.DayValidationStatus
import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.MealPlanDayEntity
import com.example.meal.data.model.MealPlanEntity
import com.example.ui.components.AppCard
import com.example.ui.components.AppChip
import com.example.ui.theme.BazarTheme

@Composable
fun MealDashboardScreen(
    selectedMonth: Int,
    selectedYear: Int,
    currentPlan: MealPlanEntity?,
    planDays: List<MealPlanDayEntity>,
    categories: List<FoodCategoryEntity>,
    foods: List<FoodItemEntity>,
    aiConfig: AiConfigurationEntity?,
    onNavigateTo: (MealSubsection) -> Unit,
    onGeneratePlanClick: () -> Unit,
    onOpenOfflinePlannerClick: () -> Unit = { onNavigateTo(MealSubsection.MEAL_PLANS) }
) {
    val monthKey = String.format("%04d-%02d", selectedYear, selectedMonth)
    val monthLabel = BengaliFormatter.formatMonthLabel(monthKey)
    val isAiVerified = aiConfig?.lastConnectionStatus == AiConnectionStatus.VERIFIED
    val activeFoodCount = foods.count { it.isActive }
    val invalidDaysCount = planDays.count { it.validationStatus != DayValidationStatus.VALID }
    var showRules by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = BazarTheme.colors.pr,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "স্মার্ট মিল প্ল্যানার",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "নির্বাচিত মাস: $monthLabel",
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 13.sp
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isAiVerified) Color.White.copy(alpha = 0.18f) else Color(0xFFD32F2F)
                        ) {
                            Text(
                                text = if (isAiVerified) "✓ AI যাচাইকৃত" else "⚠ AI যাচাই বাকি • UNVERIFIED",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (currentPlan != null && planDays.isNotEmpty()) {
                        Text(
                            text = "${BengaliFormatter.toBengaliDigits(planDays.size.toString())} দিনের প্ল্যান সংরক্ষিত আছে" +
                                if (invalidDaysCount == 0) " • সব নিয়ম সঠিক" else " • ${BengaliFormatter.toBengaliDigits(invalidDaysCount.toString())} দিনে ত্রুটি",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        Text(
                            text = "$monthLabel-এর জন্য এখনো কোনো মিল প্ল্যান তৈরি হয়নি।",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 13.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onOpenOfflinePlannerClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = BazarTheme.colors.pr
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("meal_dashboard_offline_cta")
                        ) {
                            Text(
                                text = "অফলাইন প্ল্যানার",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        Button(
                            onClick = {
                                if (isAiVerified) {
                                    onGeneratePlanClick()
                                    onNavigateTo(MealSubsection.MEAL_PLANS)
                                } else {
                                    onNavigateTo(MealSubsection.AI_CONFIG)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.2f),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("meal_dashboard_primary_cta")
                        ) {
                            Icon(
                                imageVector = if (isAiVerified) Icons.Default.AutoAwesome else Icons.Default.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = if (isAiVerified) "AI প্ল্যান" else "AI সেটআপ",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        // Quick Stats & Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardShortcutCard(
                    title = "খাবার চেকলিস্ট",
                    subtitle = "${BengaliFormatter.toBengaliDigits(activeFoodCount.toString())}/${BengaliFormatter.toBengaliDigits(foods.size.toString())} নির্বাচিত • ${BengaliFormatter.toBengaliDigits(categories.size.toString())} বিভাগ",
                    icon = Icons.Default.Fastfood,
                    onClick = { onNavigateTo(MealSubsection.FOOD_ITEMS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_card_foods")
                )
                DashboardShortcutCard(
                    title = "মিল প্ল্যান তৈরি",
                    subtitle = "অফলাইন বা AI প্ল্যানার সেটিংস",
                    icon = Icons.Default.CalendarMonth,
                    onClick = { onNavigateTo(MealSubsection.MEAL_PLANS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_card_plans")
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardShortcutCard(
                    title = "মিল লিস্ট",
                    subtitle = if (planDays.isEmpty()) "তৈরি করা তালিকা দেখুন" else "সাপ্তাহিক ও মাসিক তালিকা দেখুন",
                    icon = Icons.Default.RestaurantMenu,
                    onClick = { onNavigateTo(MealSubsection.MEAL_LIST) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_card_meal_list")
                )
                DashboardShortcutCard(
                    title = "গ্রোসারি ও ফর্দ",
                    subtitle = "সাপ্তাহিক/মাসিক ফর্দ ও বাজার ট্রান্সফার",
                    icon = Icons.Default.ListAlt,
                    onClick = { onNavigateTo(MealSubsection.GROCERY_LISTS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_card_grocery")
                )
            }
        }

        // Meal Rules Summary Card
        item {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "বাধ্যতামূলক মিল প্ল্যান নিয়মাবলী",
                            color = BazarTheme.colors.tx,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        IconButton(
                            onClick = { showRules = !showRules },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dashboard_rules_info_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "নিয়মাবলী",
                                tint = if (showRules) BazarTheme.colors.pr else BazarTheme.colors.mu
                            )
                        }
                    }

                    if (showRules) {
                        Text(
                            text = "• সকালে চেকলিস্ট থেকে ঠিক ১টি খাবার\n" +
                                "• দুপুরে ভাত + ১টি ভাজি + (মাংস / মাছ+তরকারি / ডিম+নিরামিষ তরকারি), সাথে ডাল ও সালাদ\n" +
                                "• সাধারণ দিনে রাতের খাবার থাকবে না (শুধু ভর্তা দিবসে ১টি নিরামিষ তরকারি)\n" +
                                "• পরপর দুই দিন মাছ, মাংস, ডিম বা ভর্তা নয় এবং মাংসের দিনে চামড়া ভাজি নয়",
                            color = BazarTheme.colors.mu,
                            fontSize = 13.sp,
                            lineHeight = 20.sp
                        )
                        if (planDays.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { onNavigateTo(MealSubsection.GROCERY_LISTS) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .padding(top = 4.dp)
                            ) {
                                Text("গ্রোসারি ফর্দ তৈরি ও বাজার তালিকায় পাঠান", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppCard(
        modifier = modifier,
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = BazarTheme.colors.pr2,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = BazarTheme.colors.pr,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Text(
                text = title,
                color = BazarTheme.colors.tx,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Text(
                text = subtitle,
                color = BazarTheme.colors.mu,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}
