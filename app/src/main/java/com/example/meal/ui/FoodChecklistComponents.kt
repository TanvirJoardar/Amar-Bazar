package com.example.meal.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.BengaliFormatter
import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodRecipeIngredient
import com.example.ui.components.AppCard
import com.example.ui.theme.BazarTheme

@Composable
internal fun MainSectionHeader(
    title: String,
    activeCount: Int,
    totalCount: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = BazarTheme.colors.pr,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
        Text(
            text = "নির্বাচিত: ${BengaliFormatter.toBengaliDigits(activeCount.toString())}/${BengaliFormatter.toBengaliDigits(totalCount.toString())}",
            color = BazarTheme.colors.mu,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp
        )
    }
}

@Composable
internal fun CategoryChecklistCard(
    cat: FoodCategoryEntity,
    allItemsInCat: List<FoodItemEntity>,
    visibleItems: List<FoodItemEntity>,
    isExpanded: Boolean,
    recipesByFoodId: Map<Long, List<FoodRecipeIngredient>>,
    onToggleExpand: () -> Unit,
    onEditCategory: () -> Unit,
    onToggleFoodActive: (FoodItemEntity) -> Unit,
    onBatchSetActive: (Boolean) -> Unit,
    onEditFood: (FoodItemEntity) -> Unit,
    onEditRecipe: (FoodItemEntity) -> Unit
) {
    val activeCatCount = allItemsInCat.count { it.isActive }
    val allSelected = allItemsInCat.isNotEmpty() && activeCatCount == allItemsInCat.size

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(vertical = 2.dp)
                    .testTag("category_header_${cat.id}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cat.name,
                        color = BazarTheme.colors.tx,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "নির্বাচিত: ${BengaliFormatter.toBengaliDigits(activeCatCount.toString())}/${BengaliFormatter.toBengaliDigits(allItemsInCat.size.toString())}টি" +
                            if (cat.description.isNotBlank()) " • ${cat.description}" else "",
                        color = BazarTheme.colors.mu,
                        fontSize = 12.sp
                    )
                }
                IconButton(
                    onClick = onEditCategory,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "বিভাগ সম্পাদনা",
                        tint = BazarTheme.colors.mu,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "সংকুচিত করুন" else "প্রসারিত করুন",
                    tint = BazarTheme.colors.mu
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    if (allItemsInCat.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { onBatchSetActive(!allSelected) },
                                modifier = Modifier.testTag("batch_toggle_${cat.id}")
                            ) {
                                Text(
                                    text = if (allSelected) "সব টিক সরান" else "সব নির্বাচন করুন",
                                    fontSize = 12.sp,
                                    color = BazarTheme.colors.pr,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (visibleItems.isEmpty()) {
                        Text(
                            text = "এই বিভাগে কোনো খাবার নেই।",
                            color = BazarTheme.colors.mu,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        visibleItems.forEachIndexed { idx, item ->
                            if (idx > 0) {
                                HorizontalDivider(color = BazarTheme.colors.bd.copy(alpha = 0.6f))
                            }
                            val ingCount = recipesByFoodId[item.id]?.size ?: 0
                            FoodChecklistRow(
                                item = item,
                                ingredientCount = ingCount,
                                onToggleActive = { onToggleFoodActive(item) },
                                onEditClick = { onEditFood(item) },
                                onRecipeClick = { onEditRecipe(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodChecklistRow(
    item: FoodItemEntity,
    ingredientCount: Int,
    onToggleActive: () -> Unit,
    onEditClick: () -> Unit,
    onRecipeClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleActive)
            .padding(vertical = 6.dp)
            .testTag("food_row_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Checkbox(
            checked = item.isActive,
            onCheckedChange = { onToggleActive() },
            colors = CheckboxDefaults.colors(
                checkedColor = BazarTheme.colors.pr,
                uncheckedColor = BazarTheme.colors.mu
            ),
            modifier = Modifier.testTag("food_check_${item.id}")
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = item.name,
                    color = if (item.isActive) BazarTheme.colors.tx else BazarTheme.colors.mu,
                    fontWeight = if (item.isActive) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 14.sp
                )
                if (item.itemCode.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = BazarTheme.colors.bg
                    ) {
                        Text(
                            text = item.itemCode,
                            color = BazarTheme.colors.mu,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 3.dp)
            ) {
                if (item.containsFish) SmallTag("মাছ", BazarTheme.colors.pr2, BazarTheme.colors.pr)
                if (item.containsMeat) SmallTag("মাংস", BazarTheme.colors.deleteBg, BazarTheme.colors.rd)
                if (item.containsEgg) SmallTag("ডিম", BazarTheme.colors.ac.copy(alpha = 0.16f), BazarTheme.colors.ac)
                if (item.isBhorta) SmallTag("ভর্তা", BazarTheme.colors.pr2, BazarTheme.colors.pr)
                if (item.isDal) SmallTag("ডাল", BazarTheme.colors.pr2, BazarTheme.colors.pr)
                if (item.isSkinFry) SmallTag("চামড়া ভাজি", BazarTheme.colors.deleteBg, BazarTheme.colors.rd)

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (ingredientCount > 0) BazarTheme.colors.bg else BazarTheme.colors.deleteBg,
                    border = BorderStroke(1.dp, BazarTheme.colors.bd),
                    modifier = Modifier.clickable(onClick = onRecipeClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Restaurant,
                            contentDescription = "উপকরণ সম্পাদনা",
                            tint = if (ingredientCount > 0) BazarTheme.colors.pr else BazarTheme.colors.rd,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (ingredientCount > 0) {
                                "উপকরণ: ${BengaliFormatter.toBengaliDigits(ingredientCount.toString())}"
                            } else {
                                "উপকরণ নেই"
                            },
                            fontSize = 11.sp,
                            color = if (ingredientCount > 0) BazarTheme.colors.tx else BazarTheme.colors.rd,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        IconButton(
            onClick = onEditClick,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "খাবার সম্পাদনা",
                tint = BazarTheme.colors.mu,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SmallTag(text: String, bg: Color, fg: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
