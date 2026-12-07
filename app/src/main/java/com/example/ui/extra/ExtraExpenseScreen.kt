package com.example.ui.extra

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExtraExpenseEntity
import com.example.domain.BengaliFormatter
import com.example.ui.components.AppCard
import com.example.ui.components.AppExtendedFab
import com.example.ui.theme.BazarTheme

@Composable
fun ExtraExpenseScreen(
    extras: List<ExtraExpenseEntity>,
    onDeleteExtra: (ExtraExpenseEntity) -> Unit,
    onAddExtraClick: () -> Unit
) {
    var extraToDelete by remember { mutableStateOf<ExtraExpenseEntity?>(null) }
    val totalAmount = remember(extras) { extras.sumOf { it.amount } }

    if (extraToDelete != null) {
        AlertDialog(
            onDismissRequest = { extraToDelete = null },
            title = {
                Text(
                    text = "মুছে ফেলবেন?",
                    color = BazarTheme.colors.tx,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = "${extraToDelete?.title} (${BengaliFormatter.formatTaka(extraToDelete?.amount ?: 0.0)}) মুছে ফেলা হবে?",
                    color = BazarTheme.colors.tx,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        extraToDelete?.let { onDeleteExtra(it) }
                        extraToDelete = null
                    }
                ) {
                    Text(
                        text = "মুছুন",
                        color = BazarTheme.colors.rd,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { extraToDelete = null }) {
                    Text(
                        text = "বাতিল",
                        color = BazarTheme.colors.tx
                    )
                }
            },
            containerColor = BazarTheme.colors.card
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Month total card
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "অতিরিক্ত খরচ",
                            color = BazarTheme.colors.tx,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = BengaliFormatter.formatTaka(totalAmount),
                            color = BazarTheme.colors.ac,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Hint
            item {
                Text(
                    text = "মুছতে আইটেমে ট্যাপ করুন",
                    color = BazarTheme.colors.mu,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            // List of extras
            if (extras.isEmpty()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "এ মাসে কোনো অতিরিক্ত খরচ নেই",
                            color = BazarTheme.colors.mu,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
            } else {
                item {
                    AppCard(
                        modifier = Modifier.fillMaxWidth(),
                        padding = 0.dp
                    ) {
                        Column {
                            extras.forEachIndexed { index, extra ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { extraToDelete = extra }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("extra_item_${extra.id}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = extra.title,
                                            color = BazarTheme.colors.tx,
                                            fontSize = 15.sp,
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
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (index < extras.size - 1) {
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

            item {
                Spacer(modifier = Modifier.height(100.dp))
            }
        }

        // FAB "＋ খরচ যোগ"
        AppExtendedFab(
            text = "＋ খরচ যোগ",
            onClick = onAddExtraClick,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 16.dp),
            testTag = "add_extra_fab"
        )
    }
}
