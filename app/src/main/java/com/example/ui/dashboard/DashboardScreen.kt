package com.example.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryEntity
import com.example.data.model.ExtraExpenseEntity
import com.example.data.model.ItemEntity
import com.example.data.model.MonthEntity
import com.example.domain.BengaliFormatter
import com.example.domain.PriceCalculator
import com.example.ui.components.AppCard
import com.example.ui.components.AppProgressBar
import com.example.ui.components.HeroProgressRing
import com.example.ui.theme.BazarTheme

import com.example.data.model.ItemPurchaseEntity
import com.example.domain.UnitType

@Composable
fun DashboardScreen(
    currentMonthKey: String,
    monthEntity: MonthEntity?,
    categories: List<CategoryEntity>,
    items: List<ItemEntity>,
    extras: List<ExtraExpenseEntity>,
    purchases: List<ItemPurchaseEntity> = emptyList(),
    onOpenBudgetSheet: () -> Unit,
    onNavigateToExtras: () -> Unit
) {
    val budget = monthEntity?.budget ?: 20000.0

    // Only active (not disabled) items are counted
    val activeItems = remember(items) { items.filter { !it.disabled } }
    val disabledCount = remember(items) { items.count { it.disabled } }

    val itemCostMap = remember(activeItems, purchases) {
        activeItems.associate { item ->
            val itemPurchases = purchases.filter { it.itemId == item.id }
            val pair = if (itemPurchases.isNotEmpty()) {
                val boughtSpent = itemPurchases.sumOf { it.price }
                val boughtQty = itemPurchases.sumOf { it.qty }
                val isDirect = UnitType.isDirect(item.buyUnit)
                val remQty = if (isDirect) 0.0 else maxOf(0.0, item.buyQty - boughtQty)
                val remCost = if (isDirect) {
                    maxOf(0.0, item.rate - boughtSpent)
                } else {
                    PriceCalculator.calculateEstimated(item.rate, remQty, item.buyUnit)
                }
                Pair(boughtSpent, remCost)
            } else {
                if (item.done) {
                    Pair(PriceCalculator.calculateCost(item.actualPrice, item.estimated), 0.0)
                } else {
                    Pair(0.0, item.estimated)
                }
            }
            item.id to pair
        }
    }

    val doneActiveItems = remember(activeItems, itemCostMap) {
        activeItems.filter { it.done || ((itemCostMap[it.id]?.second ?: 1.0) <= 0.001 && (itemCostMap[it.id]?.first ?: 0.0) > 0.0) }
    }

    val boughtBazar = remember(itemCostMap) {
        itemCostMap.values.sumOf { it.first }
    }
    val remainingPlan = remember(itemCostMap) {
        itemCostMap.values.sumOf { it.second }
    }
    val totalPlan = remember(activeItems) {
        activeItems.sumOf { it.estimated }
    }
    val totalExtras = remember(extras) {
        extras.sumOf { it.amount }
    }

    val spent = boughtBazar + totalExtras
    val remainingBudget = budget - spent
    val budgetProgress = if (budget > 0) (spent / budget).toFloat() else 0f
    val bazarProgress = if (totalPlan > 0) (boughtBazar / totalPlan).toFloat() else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .widthIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero card (green gradient, tappable)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(BazarTheme.colors.heroGradient)
                .clickable(onClick = onOpenBudgetSheet)
                .padding(16.dp)
                .testTag("dashboard_hero_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HeroProgressRing(progress = budgetProgress)

                Column(
                    modifier = Modifier.padding(start = 16.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "এ মাসের মোট খরচ",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = BengaliFormatter.formatTaka(spent),
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "বাজেট ${BengaliFormatter.formatTaka(budget)} ✎",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 2. Three small cards in a row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // কার্ড ১: বাকি
            AppCard(
                modifier = Modifier.weight(1f),
                padding = 10.dp
            ) {
                Column {
                    Text(
                        text = "বাকি",
                        color = BazarTheme.colors.mu,
                        fontSize = 12.sp
                    )
                    Text(
                        text = BengaliFormatter.formatTaka(remainingBudget),
                        color = if (remainingBudget < 0) BazarTheme.colors.rd else BazarTheme.colors.pr,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // কার্ড ২: বাজার
            AppCard(
                modifier = Modifier.weight(1f),
                padding = 10.dp
            ) {
                Column {
                    Text(
                        text = "বাজার",
                        color = BazarTheme.colors.mu,
                        fontSize = 12.sp
                    )
                    Text(
                        text = BengaliFormatter.formatTaka(boughtBazar),
                        color = BazarTheme.colors.tx,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // কার্ড ৩: অতিরিক্ত
            AppCard(
                modifier = Modifier.weight(1f),
                padding = 10.dp
            ) {
                Column {
                    Text(
                        text = "অতিরিক্ত",
                        color = BazarTheme.colors.mu,
                        fontSize = 12.sp
                    )
                    Text(
                        text = BengaliFormatter.formatTaka(totalExtras),
                        color = BazarTheme.colors.ac,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 3. Total bazar card
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "মোট বাজার (সক্রিয় আইটেম)",
                        color = BazarTheme.colors.tx,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = BengaliFormatter.formatTaka(totalPlan),
                        color = BazarTheme.colors.tx,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                AppProgressBar(progress = bazarProgress)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "কেনা হয়েছে: ${BengaliFormatter.formatTaka(boughtBazar)}",
                        color = BazarTheme.colors.pr,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "এখনো বাকি: ${BengaliFormatter.formatTaka(remainingPlan)}",
                        color = BazarTheme.colors.mu,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                val itemsSummary = buildString {
                    append("${BengaliFormatter.toBengaliDigits(doneActiveItems.size)}/${BengaliFormatter.toBengaliDigits(activeItems.size)} আইটেম কেনা")
                    if (disabledCount > 0) {
                        append(" · ${BengaliFormatter.toBengaliDigits(disabledCount)}টি বাদ")
                    }
                }
                Text(
                    text = itemsSummary,
                    color = BazarTheme.colors.mu,
                    fontSize = 12.sp
                )
            }
        }

        // 4. Category spending card
        val catSpendList = remember(categories, activeItems, itemCostMap) {
            categories.mapNotNull { cat ->
                val catItems = activeItems.filter { it.categoryId == cat.id }
                if (catItems.isEmpty()) return@mapNotNull null
                val catPlanned = catItems.sumOf { it.estimated }
                val catBought = catItems.sumOf { itemCostMap[it.id]?.first ?: 0.0 }
                CatSpend(cat, catPlanned, catBought)
            }
        }

        if (catSpendList.isNotEmpty()) {
            val maxCatValue = remember(catSpendList) {
                catSpendList.maxOfOrNull { maxOf(it.bought, it.planned) } ?: 1.0
            }

            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "সেকশন অনুযায়ী খরচ",
                        color = BazarTheme.colors.tx,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )

                    catSpendList.forEach { catSpend ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${catSpend.category.emoji} ${catSpend.category.name}",
                                    color = BazarTheme.colors.tx,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${BengaliFormatter.formatTaka(catSpend.bought)} / ${BengaliFormatter.formatTaka(catSpend.planned)}",
                                    color = BazarTheme.colors.mu,
                                    fontSize = 13.sp
                                )
                            }
                            val progressRatio = (catSpend.bought / maxCatValue).toFloat().coerceIn(0f, 1f)
                            AppProgressBar(
                                progress = progressRatio,
                                height = 6.dp
                            )
                        }
                    }
                }
            }
        }

        // 5. Recent extras card
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "সাম্প্রতিক অতিরিক্ত খরচ",
                        color = BazarTheme.colors.tx,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "সব দেখুন",
                        color = BazarTheme.colors.pr,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable(onClick = onNavigateToExtras)
                            .testTag("see_all_extras_link")
                    )
                }

                if (extras.isEmpty()) {
                    Text(
                        text = "কিছু নেই",
                        color = BazarTheme.colors.mu,
                        fontSize = 13.sp
                    )
                } else {
                    extras.take(3).forEach { extra ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = extra.title,
                                    color = BazarTheme.colors.tx,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = extra.date,
                                    color = BazarTheme.colors.mu,
                                    fontSize = 12.sp
                                )
                            }
                            Text(
                                text = BengaliFormatter.formatTaka(extra.amount),
                                color = BazarTheme.colors.ac,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

private data class CatSpend(
    val category: CategoryEntity,
    val planned: Double,
    val bought: Double
)
