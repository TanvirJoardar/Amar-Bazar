package com.example.ui.list

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryEntity
import com.example.data.model.ItemEntity
import com.example.data.model.ItemPurchaseEntity
import com.example.domain.BengaliFormatter
import com.example.domain.PriceCalculator
import com.example.domain.UnitType
import com.example.ui.components.AppCard
import com.example.ui.components.AppCheckBox
import com.example.ui.components.AppExtendedFab
import com.example.ui.components.AppProgressBar
import com.example.ui.theme.BazarTheme

@Composable
fun ShoppingListScreen(
    categories: List<CategoryEntity>,
    items: List<ItemEntity>,
    purchases: List<ItemPurchaseEntity>,
    isHistoryView: Boolean = false,
    currentMonthKey: String = "",
    onReturnToCurrentMonth: () -> Unit = {},
    onToggleDone: (ItemEntity) -> Unit,
    onToggleDisabled: (ItemEntity) -> Unit,
    onItemClick: (ItemEntity) -> Unit,
    onRecordPurchaseClick: (ItemEntity) -> Unit,
    onEditCategoryClick: (CategoryEntity) -> Unit,
    onNewCategoryClick: () -> Unit,
    onNewItemClick: () -> Unit
) {
    // Map to track expanded/collapsed state per category (default expanded = true)
    val expandedMap = remember { mutableStateMapOf<Long, Boolean>() }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isHistoryView) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BazarTheme.colors.card,
                        border = BorderStroke(1.dp, BazarTheme.colors.pr.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_view_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ইতিহাস থেকে দেখা হচ্ছে",
                                    color = BazarTheme.colors.ac,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${BengaliFormatter.formatMonthLabel(currentMonthKey)}-এর তালিকা",
                                    color = BazarTheme.colors.tx,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = BazarTheme.colors.pr2,
                                border = BorderStroke(1.dp, BazarTheme.colors.pr.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onReturnToCurrentMonth)
                                    .testTag("return_to_current_month_btn")
                            ) {
                                Text(
                                    text = "চলতি মাসে ফিরুন",
                                    color = BazarTheme.colors.pr,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            items(categories, key = { it.id }) { category ->
                val categoryItems = items.filter { it.categoryId == category.id }
                val activeItems = categoryItems.filter { !it.disabled }
                val doneActiveCount = activeItems.count { it.done }
                val isExpanded = expandedMap[category.id] ?: true

                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    padding = 0.dp
                ) {
                    Column {
                        // Category Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedMap[category.id] = !isExpanded }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${category.emoji} ${category.name}",
                                color = BazarTheme.colors.tx,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${BengaliFormatter.toBengaliDigits(doneActiveCount)}/${BengaliFormatter.toBengaliDigits(activeItems.size)}",
                                    color = BazarTheme.colors.mu,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )

                                IconButton(
                                    onClick = { onEditCategoryClick(category) },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("edit_cat_${category.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "ক্যাটেগরি এডিট",
                                        tint = BazarTheme.colors.mu,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
                                    contentDescription = if (isExpanded) "বন্ধ করুন" else "খুলুন",
                                    tint = BazarTheme.colors.mu,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Category items
                        AnimatedVisibility(visible = isExpanded) {
                            Column {
                                if (categoryItems.isEmpty()) {
                                    Text(
                                        text = "খালি — আইটেম যোগ করুন",
                                        color = BazarTheme.colors.mu,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                    )
                                } else {
                                    HorizontalDivider(color = BazarTheme.colors.bd, thickness = 1.dp)
                                    categoryItems.forEachIndexed { index, item ->
                                        val itemPurchases = purchases.filter { it.itemId == item.id }
                                        ItemRow(
                                            item = item,
                                            purchases = itemPurchases,
                                            onToggleDone = { onToggleDone(item) },
                                            onToggleDisabled = { onToggleDisabled(item) },
                                            onItemClick = { onItemClick(item) },
                                            onRecordPurchaseClick = { onRecordPurchaseClick(item) }
                                        )
                                        if (index < categoryItems.size - 1) {
                                            HorizontalDivider(
                                                color = BazarTheme.colors.bd.copy(alpha = 0.5f),
                                                thickness = 1.dp,
                                                modifier = Modifier.padding(horizontal = 14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom of the list: dashed/outlined full-width button "＋ নতুন ক্যাটেগরি"
            item {
                OutlinedButton(
                    onClick = onNewCategoryClick,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BazarTheme.colors.pr),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_category_btn")
                ) {
                    Text(
                        text = "＋ নতুন ক্যাটেগরি",
                        color = BazarTheme.colors.pr,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }

        // Floating Action Button "＋ আইটেম"
        AppExtendedFab(
            text = "＋ আইটেম",
            onClick = onNewItemClick,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 16.dp),
            testTag = "add_item_fab"
        )
    }
}

@Composable
private fun ItemRow(
    item: ItemEntity,
    purchases: List<ItemPurchaseEntity>,
    onToggleDone: () -> Unit,
    onToggleDisabled: () -> Unit,
    onItemClick: () -> Unit,
    onRecordPurchaseClick: () -> Unit
) {
    val alpha = if (item.disabled) 0.45f else 1f
    val isDone = item.done && !item.disabled
    val isDirect = UnitType.isDirect(item.buyUnit)

    val totalBoughtQty = remember(purchases) { purchases.sumOf { it.qty } }
    val totalSpent = remember(purchases) { purchases.sumOf { it.price } }
    val hasPurchases = purchases.isNotEmpty()

    val remainingQty = remember(item.buyQty, totalBoughtQty, isDirect) {
        if (isDirect) 1.0 else maxOf(0.0, item.buyQty - totalBoughtQty)
    }

    val progress = remember(item.buyQty, totalBoughtQty, isDirect, item.rate, totalSpent) {
        if (isDirect) {
            if (item.rate > 0) (totalSpent / item.rate).toFloat().coerceIn(0f, 1f) else 0f
        } else {
            if (item.buyQty > 0) (totalBoughtQty / item.buyQty).toFloat().coerceIn(0f, 1f) else 0f
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // [check box]
        AppCheckBox(
            checked = isDone,
            enabled = !item.disabled,
            onCheckedChange = onToggleDone
        )

        Spacer(modifier = Modifier.width(10.dp))

        // [name (bold) + bought/remaining line + mini progress] - clickable to open item sheet
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onItemClick)
                .testTag("item_click_${item.id}")
        ) {
            Text(
                text = item.name,
                color = if (isDone) BazarTheme.colors.mu else BazarTheme.colors.tx,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
            )

            // Small line: shows (bought / total · rate) when purchases exist, else (total · rate)
            val smallLine = remember(item, hasPurchases, totalBoughtQty, isDirect, totalSpent) {
                if (isDirect) {
                    if (hasPurchases && totalSpent > 0) {
                        val spentStr = BengaliFormatter.formatTaka(totalSpent)
                        val totalCostStr = BengaliFormatter.formatTaka(item.rate)
                        "$spentStr / $totalCostStr"
                    } else {
                        "সরাসরি টাকা"
                    }
                } else {
                    val totalStr = BengaliFormatter.formatQuantity(item.buyQty)
                    val baseUnit = UnitType.baseUnitOf(item.buyUnit)
                    val rateStr = BengaliFormatter.formatTaka(item.rate)
                    if (hasPurchases && totalBoughtQty > 0) {
                        val boughtStr = BengaliFormatter.formatQuantity(totalBoughtQty)
                        "($boughtStr / $totalStr) ${item.buyUnit}  · $rateStr/$baseUnit"
                    } else {
                        "$totalStr ${item.buyUnit}  · $rateStr/$baseUnit"
                    }
                }
            }

            Text(
                text = smallLine,
                color = BazarTheme.colors.mu,
                fontSize = 12.sp
            )

            // Subtle mini progress bar when partial purchases exist
            if (hasPurchases && progress > 0f) {
                Spacer(modifier = Modifier.height(3.dp))
                AppProgressBar(
                    progress = progress,
                    height = 3.dp
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Quick "+ কেনা" button
        if (!item.disabled) {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onRecordPurchaseClick)
                    .testTag("record_purchase_btn_${item.id}"),
                shape = RoundedCornerShape(8.dp),
                color = if (isDone) BazarTheme.colors.bg else BazarTheme.colors.pr2,
                border = BorderStroke(1.dp, if (isDone) BazarTheme.colors.bd else BazarTheme.colors.pr.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = if (isDone) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = "কেনা যোগ",
                        tint = if (isDone) BazarTheme.colors.mu else BazarTheme.colors.pr,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isDone) "সম্পন্ন" else "কেনা",
                        color = if (isDone) BazarTheme.colors.mu else BazarTheme.colors.pr,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))
        }

        // [price column]
        val totalPlanCost = remember(item, isDirect) {
            if (isDirect) item.rate else item.estimated
        }
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier
                .clickable(onClick = onItemClick)
                .testTag("item_price_${item.id}")
        ) {
            if (hasPurchases) {
                val remTaka = maxOf(0.0, totalPlanCost - totalSpent)
                Text(
                    text = "${BengaliFormatter.formatTaka(totalSpent)} / ${BengaliFormatter.formatTaka(totalPlanCost)}",
                    color = if (isDone) BazarTheme.colors.mu else BazarTheme.colors.tx,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (remTaka <= 0.001) "সম্পন্ন ✓" else "বাকি ${BengaliFormatter.formatTaka(remTaka)}",
                    color = if (remTaka <= 0.001) BazarTheme.colors.pr else BazarTheme.colors.ac,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            } else {
                Text(
                    text = BengaliFormatter.formatTaka(totalPlanCost),
                    color = if (isDone) BazarTheme.colors.mu else BazarTheme.colors.tx,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        // [eye button 👁️/🙈]
        Box(
            modifier = Modifier
                .size(34.dp)
                .clickable(onClick = onToggleDisabled)
                .testTag("item_eye_${item.id}"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (item.disabled) "🙈" else "👁️",
                fontSize = 17.sp
            )
        }
    }
}
