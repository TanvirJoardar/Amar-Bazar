package com.example.meal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BazarTheme

enum class AppSection {
    BAZAR,
    MEAL
}

enum class MealSubsection(
    val title: String,
    val subtitle: String,
    val tag: String
) {
    DASHBOARD("মিল ড্যাশবোর্ড", "মাসিক সারসংক্ষেপ ও দ্রুত অ্যাক্সেস", "drawer_meal_dashboard"),
    FOOD_ITEMS("খাবার চেকলিস্ট ও ম্যাপিং", "চেকলিস্ট, তরকারি↔মাছ ম্যাপিং ও উপকরণ তালিকা", "drawer_meal_foods"),
    MEAL_PLANS("মিল প্ল্যান তৈরি", "অফলাইন ও AI দিয়ে প্ল্যান তৈরির সেটিংস", "drawer_meal_plans"),
    MEAL_LIST("মিল লিস্ট", "তৈরি করা ও সংরক্ষিত খাবারের তালিকা", "drawer_meal_list"),
    GROCERY_LISTS("গ্রোসারি ও বাজার ফর্দ", "সাপ্তাহিক/মাসিক ফর্দ ও বাজার ট্রান্সফার", "drawer_meal_grocery"),
    AI_CONFIG("AI সেটিংস (Gemini)", "API Key, মডেল ও সংযোগ যাচাই", "drawer_meal_ai")
}

@Composable
fun MealDrawerContent(
    currentSection: AppSection,
    currentMealSubsection: MealSubsection,
    aiVerified: Boolean,
    onSelectBazar: () -> Unit,
    onSelectMealSubsection: (MealSubsection) -> Unit
) {
    ModalDrawerSheet(
        modifier = Modifier.widthIn(max = 310.dp),
        drawerContainerColor = BazarTheme.colors.card,
        drawerContentColor = BazarTheme.colors.tx
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 20.dp)
        ) {
            // App Brand Header
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = BazarTheme.colors.pr,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "আমার বাজার ও মিল",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "মাসিক বাজার, খাবার পরিকল্পনা ও স্মার্ট ফর্দ",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Primary Section 1: Bazar
            Text(
                text = "প্রধান মডিউল",
                color = BazarTheme.colors.mu,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
            NavigationDrawerItem(
                label = {
                    Column {
                        Text(
                            text = "🛒 বাজার (Bazar)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "মাসিক কেনাকাটা, বাজেট, ইউনিট ও ইতিহাস",
                            fontSize = 11.sp,
                            color = BazarTheme.colors.mu
                        )
                    }
                },
                selected = currentSection == AppSection.BAZAR,
                onClick = onSelectBazar,
                icon = {
                    Icon(
                        imageVector = Icons.Default.ShoppingCart,
                        contentDescription = "বাজার মডিউল"
                    )
                },
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = BazarTheme.colors.pr2,
                    selectedIconColor = BazarTheme.colors.pr,
                    selectedTextColor = BazarTheme.colors.pr,
                    unselectedContainerColor = Color.Transparent,
                    unselectedIconColor = BazarTheme.colors.mu,
                    unselectedTextColor = BazarTheme.colors.tx
                ),
                modifier = Modifier
                    .padding(vertical = 2.dp)
                    .testTag("drawer_bazar_section")
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = BazarTheme.colors.bd
            )

            // Primary Section 2: Meal
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🍽️ মিল (Meal Planner)",
                    color = BazarTheme.colors.pr,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (aiVerified) BazarTheme.colors.pr2 else BazarTheme.colors.deleteBg
                ) {
                    Text(
                        text = if (aiVerified) "AI যুক্ত" else "AI যাচাই বাকি",
                        color = if (aiVerified) BazarTheme.colors.pr else BazarTheme.colors.rd,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            MealSubsection.entries.forEach { subsection ->
                val isSelected = currentSection == AppSection.MEAL && currentMealSubsection == subsection
                NavigationDrawerItem(
                    label = {
                        Column {
                            Text(
                                text = subsection.title,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 14.sp
                            )
                            Text(
                                text = subsection.subtitle,
                                fontSize = 11.sp,
                                color = BazarTheme.colors.mu
                            )
                        }
                    },
                    selected = isSelected,
                    onClick = { onSelectMealSubsection(subsection) },
                    icon = {
                        Icon(
                            imageVector = iconForMealSubsection(subsection),
                            contentDescription = subsection.title,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = BazarTheme.colors.pr2,
                        selectedIconColor = BazarTheme.colors.pr,
                        selectedTextColor = BazarTheme.colors.pr,
                        unselectedContainerColor = Color.Transparent,
                        unselectedIconColor = BazarTheme.colors.mu,
                        unselectedTextColor = BazarTheme.colors.tx
                    ),
                    modifier = Modifier
                        .padding(vertical = 2.dp)
                        .testTag(subsection.tag)
                )
            }
        }
    }
}

private fun iconForMealSubsection(sub: MealSubsection): ImageVector {
    return when (sub) {
        MealSubsection.DASHBOARD -> Icons.Default.Dashboard
        MealSubsection.FOOD_ITEMS -> Icons.Default.Fastfood
        MealSubsection.MEAL_PLANS -> Icons.Default.CalendarMonth
        MealSubsection.MEAL_LIST -> Icons.Default.RestaurantMenu
        MealSubsection.GROCERY_LISTS -> Icons.Default.ListAlt
        MealSubsection.AI_CONFIG -> Icons.Default.Settings
    }
}
