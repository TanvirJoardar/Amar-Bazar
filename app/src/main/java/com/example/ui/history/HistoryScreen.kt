package com.example.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MonthEntity
import com.example.data.repository.BazarRepository
import com.example.domain.BengaliFormatter
import com.example.domain.PriceCalculator
import com.example.ui.components.AppCard
import com.example.ui.components.AppChip
import com.example.ui.components.AppProgressBar
import com.example.ui.theme.BazarTheme
import kotlinx.coroutines.flow.first

data class MonthSummary(
    val month: MonthEntity,
    val doneCount: Int,
    val activeCount: Int,
    val bazarSpent: Double,
    val extraSpent: Double,
    val totalSpent: Double,
    val progress: Float
)

@Composable
fun HistoryScreen(
    months: List<MonthEntity>,
    repository: BazarRepository,
    onSelectMonth: (String) -> Unit
) {
    val monthSummariesState = produceState<List<MonthSummary>>(initialValue = emptyList(), key1 = months) {
        val list = mutableListOf<MonthSummary>()
        for (m in months) {
            val items = repository.getItemsForMonth(m.key).first()
            val extras = repository.getExtrasForMonth(m.key).first()
            val monthPurchases = repository.getPurchasesForMonth(m.key).first()
            val activeItems = items.filter { !it.disabled }
            val doneCount = activeItems.count { it.done }
            val bazarSpent = activeItems.sumOf { item ->
                val itemP = monthPurchases.filter { it.itemId == item.id }
                if (itemP.isNotEmpty()) {
                    itemP.sumOf { it.price }
                } else if (item.done) {
                    PriceCalculator.calculateCost(item.actualPrice, item.estimated)
                } else {
                    0.0
                }
            }
            val extraSpent = extras.sumOf { it.amount }
            val totalSpent = bazarSpent + extraSpent
            val progress = if (m.budget > 0) (totalSpent / m.budget).toFloat().coerceIn(0f, 1f) else 0f
            list.add(
                MonthSummary(
                    month = m,
                    doneCount = doneCount,
                    activeCount = activeItems.size,
                    bazarSpent = bazarSpent,
                    extraSpent = extraSpent,
                    totalSpent = totalSpent,
                    progress = progress
                )
            )
        }
        value = list
    }

    val summaries = monthSummariesState.value

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .widthIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (summaries.isEmpty()) {
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "কোনো মাসের ইতিহাস পাওয়া যায়নি",
                        color = BazarTheme.colors.mu,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            items(summaries, key = { it.month.key }) { summary ->
                AppCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectMonth(summary.month.key) }
                        .testTag("history_card_${summary.month.key}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = BengaliFormatter.formatMonthLabel(summary.month.key),
                                color = BazarTheme.colors.tx,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )

                            val doneBengali = BengaliFormatter.toBengaliDigits(summary.doneCount)
                            val activeBengali = BengaliFormatter.toBengaliDigits(summary.activeCount)
                            AppChip(text = "$doneBengali/$activeBengali কেনা")
                        }

                        AppProgressBar(progress = summary.progress)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val bazarTaka = BengaliFormatter.formatTaka(summary.bazarSpent)
                            val extraTaka = BengaliFormatter.formatTaka(summary.extraSpent)
                            Text(
                                text = "বাজার $bazarTaka + অতিরিক্ত $extraTaka",
                                color = BazarTheme.colors.mu,
                                fontSize = 12.sp
                            )
                            Text(
                                text = BengaliFormatter.formatTaka(summary.totalSpent),
                                color = BazarTheme.colors.tx,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
