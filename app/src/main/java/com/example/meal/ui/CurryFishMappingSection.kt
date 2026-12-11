package com.example.meal.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.BengaliFormatter
import com.example.meal.data.model.FoodItemEntity
import com.example.ui.components.AppCard
import com.example.ui.theme.BazarTheme

@Composable
fun CurryFishMappingSection(
    curries: List<FoodItemEntity>,
    fishes: List<FoodItemEntity>,
    curryFishMappings: Map<Long, Set<Long>>,
    expandedCurryIds: Set<Long>,
    onToggleExpand: (Long) -> Unit,
    onUpdateMapping: (curryFoodId: Long, allowedFishIds: Set<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    val allFishIds = fishes.map { it.id }.toSet()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = BazarTheme.colors.pr2
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "তরকারি ↔ মাছ ম্যাপিং",
                    color = BazarTheme.colors.pr,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "মাছের দিনে প্রতিটি তরকারির সাথে কোন কোন মাছ রান্না করা যাবে তা ঠিক করুন। ডিফল্টভাবে সব মাছ (${BengaliFormatter.toBengaliDigits(fishes.size.toString())}টি) অনুমোদিত থাকে।",
                    color = BazarTheme.colors.tx,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }

        curries.forEach { curry ->
            val allowedIds = curryFishMappings[curry.id] ?: allFishIds
            val validAllowedCount = fishes.count { it.id in allowedIds }
            val isZero = validAllowedCount == 0
            val isExpanded = curry.id in expandedCurryIds

            AppCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mapping_curry_card_${curry.itemCode.ifBlank { curry.id.toString() }}")
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onToggleExpand(curry.id) }
                            .padding(vertical = 4.dp)
                            .testTag("mapping_curry_header_${curry.id}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (curry.itemCode.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = BazarTheme.colors.bg
                                ) {
                                    Text(
                                        text = curry.itemCode,
                                        color = BazarTheme.colors.mu,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = curry.name,
                                color = BazarTheme.colors.tx,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isZero) BazarTheme.colors.deleteBg else BazarTheme.colors.pr2
                        ) {
                            Text(
                                text = "মাছ ${BengaliFormatter.toBengaliDigits(validAllowedCount.toString())}/${BengaliFormatter.toBengaliDigits(fishes.size.toString())}",
                                color = if (isZero) BazarTheme.colors.rd else BazarTheme.colors.pr,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "সংকুচিত করুন" else "প্রসারিত করুন",
                            tint = BazarTheme.colors.mu,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(color = BazarTheme.colors.bd.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onUpdateMapping(curry.id, allFishIds) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("mapping_select_all_${curry.id}")
                                ) {
                                    Text("সব মাছ", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = { onUpdateMapping(curry.id, emptySet()) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("mapping_select_none_${curry.id}")
                                ) {
                                    Text("কোনোটি নয়", fontSize = 12.sp, color = BazarTheme.colors.rd, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            // Two-column multi-select fish list
                            fishes.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    pair.forEach { fish ->
                                        val isChecked = fish.id in allowedIds
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .alpha(if (fish.isActive) 1f else 0.5f)
                                                .clickable {
                                                    val next = if (isChecked) allowedIds - fish.id else allowedIds + fish.id
                                                    onUpdateMapping(curry.id, next)
                                                }
                                                .padding(vertical = 2.dp)
                                                .testTag("mapping_fish_${curry.id}_${fish.id}"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = { checked ->
                                                    val next = if (checked) allowedIds + fish.id else allowedIds - fish.id
                                                    onUpdateMapping(curry.id, next)
                                                },
                                                colors = CheckboxDefaults.colors(
                                                    checkedColor = BazarTheme.colors.pr,
                                                    uncheckedColor = BazarTheme.colors.mu
                                                )
                                            )
                                            Column {
                                                Text(
                                                    text = fish.name,
                                                    color = BazarTheme.colors.tx,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal
                                                )
                                                if (!fish.isActive) {
                                                    Text(
                                                        text = "তালিকায় আনচেক",
                                                        color = BazarTheme.colors.mu,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
