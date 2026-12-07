package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ItemEntity
import com.example.data.model.ItemPurchaseEntity
import com.example.domain.BengaliFormatter
import com.example.domain.PriceCalculator
import com.example.domain.UnitType
import com.example.ui.components.AppBottomSheet
import com.example.ui.components.AppCard
import com.example.ui.components.AppProgressBar
import com.example.ui.components.AppTextField
import com.example.ui.theme.BazarTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordPurchaseSheet(
    item: ItemEntity,
    purchases: List<ItemPurchaseEntity>,
    onDismiss: () -> Unit,
    onSavePurchase: (qty: Double, price: Double, date: String, note: String) -> Unit,
    onDeletePurchase: (ItemPurchaseEntity) -> Unit
) {
    val isDirect = UnitType.isDirect(item.buyUnit)
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    val totalBoughtQty = remember(purchases) { purchases.sumOf { it.qty } }
    val totalSpent = remember(purchases) { purchases.sumOf { it.price } }

    val remainingQty = remember(item.buyQty, totalBoughtQty, isDirect) {
        if (isDirect) {
            1.0
        } else {
            maxOf(0.0, item.buyQty - totalBoughtQty)
        }
    }

    val remainingTaka = remember(item, totalSpent, remainingQty, isDirect) {
        if (isDirect) {
            maxOf(0.0, item.rate - totalSpent)
        } else {
            PriceCalculator.calculateEstimated(item.rate, remainingQty, item.buyUnit)
        }
    }

    // Input fields for new purchase
    var qtyStr by remember(item.id, remainingQty) {
        val defaultQty = if (remainingQty > 0) remainingQty else item.buyQty
        mutableStateOf(if (isDirect) "1" else defaultQty.toString().removeSuffix(".0"))
    }

    var priceStr by remember(item.id, remainingQty) {
        val parsedQty = BengaliFormatter.toLatinDigits(qtyStr).toDoubleOrNull() ?: remainingQty
        val estPrice = if (isDirect) remainingTaka else PriceCalculator.calculateEstimated(item.rate, parsedQty, item.buyUnit)
        val rounded = Math.round(estPrice)
        mutableStateOf(if (Math.abs(estPrice - rounded) < 0.001) rounded.toString() else String.format(Locale.US, "%.1f", estPrice))
    }

    var dateStr by remember { mutableStateOf(today) }
    var noteStr by remember { mutableStateOf("") }

    val progress = remember(item.buyQty, totalBoughtQty, isDirect, item.rate, totalSpent) {
        if (isDirect) {
            if (item.rate > 0) (totalSpent / item.rate).toFloat().coerceIn(0f, 1f) else 0f
        } else {
            if (item.buyQty > 0) (totalBoughtQty / item.buyQty).toFloat().coerceIn(0f, 1f) else 0f
        }
    }

    AppBottomSheet(
        title = "${item.name} — কেনা যোগ করুন",
        onDismissRequest = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Status & Progress Card
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = BazarTheme.colors.bg,
                padding = 12.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val totalCost = if (isDirect) item.rate else item.estimated
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isDirect) {
                                "মাসের বাজেট: ${BengaliFormatter.formatTaka(item.rate)}"
                            } else {
                                "মাসের লক্ষ্য: ${BengaliFormatter.formatQuantity(item.buyQty)} ${item.buyUnit} (${BengaliFormatter.formatTaka(totalCost)})"
                            },
                            color = BazarTheme.colors.tx,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isDirect) {
                                "বাকি: ${BengaliFormatter.formatTaka(remainingTaka)}"
                            } else {
                                "বাকি: ${BengaliFormatter.formatQuantity(remainingQty)} ${item.buyUnit} (${BengaliFormatter.formatTaka(remainingTaka)})"
                            },
                            color = if (remainingQty <= 0.001 && (!isDirect || remainingTaka <= 0)) BazarTheme.colors.pr else BazarTheme.colors.ac,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    AppProgressBar(
                        progress = progress,
                        fillColor = if (progress >= 1f) BazarTheme.colors.pr else BazarTheme.colors.pr,
                        height = 8.dp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isDirect) {
                                "${BengaliFormatter.formatTaka(totalCost)}-র মধ্যে ${BengaliFormatter.formatTaka(totalSpent)} কেনা হয়েছে"
                            } else {
                                "${BengaliFormatter.formatQuantity(item.buyQty)} ${item.buyUnit}-র মধ্যে ${BengaliFormatter.formatQuantity(totalBoughtQty)} ${item.buyUnit} কেনা · ${BengaliFormatter.formatTaka(totalCost)}-র মধ্যে ${BengaliFormatter.formatTaka(totalSpent)} কেনা হয়েছে"
                            },
                            color = BazarTheme.colors.mu,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Input: How much was bought today
            if (!isDirect) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    AppTextField(
                        value = qtyStr,
                        onValueChange = { input ->
                            qtyStr = input
                            val parsedQty = BengaliFormatter.toLatinDigits(input).toDoubleOrNull()
                            if (parsedQty != null && parsedQty > 0) {
                                val est = PriceCalculator.calculateEstimated(item.rate, parsedQty, item.buyUnit)
                                val rounded = Math.round(est)
                                priceStr = if (Math.abs(est - rounded) < 0.001) rounded.toString() else String.format(Locale.US, "%.1f", est)
                            }
                        },
                        label = "কতটুকু কিনলেন (পরিমাণ)",
                        placeholder = "যেমন: ২",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BazarTheme.colors.pr2,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = item.buyUnit,
                                color = BazarTheme.colors.pr,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            // Input: How much price paid
            AppTextField(
                value = priceStr,
                onValueChange = { priceStr = it },
                label = "কত টাকা দিলেন (আসল দাম ৳)",
                placeholder = "যেমন: ১০০",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )

            if (!isDirect) {
                val parsedQtyPreview = BengaliFormatter.toLatinDigits(qtyStr).toDoubleOrNull() ?: 0.0
                val parsedPricePreview = BengaliFormatter.toLatinDigits(priceStr).toDoubleOrNull() ?: 0.0
                if (parsedQtyPreview > 0 && parsedPricePreview > 0) {
                    val liveRate = PriceCalculator.calculateRateFromRefPrice(
                        refPrice = parsedPricePreview,
                        refQty = parsedQtyPreview,
                        refUnit = item.buyUnit
                    )
                    val baseUnit = UnitType.baseUnitOf(item.buyUnit)
                    Text(
                        text = "বর্তমান ইউনিট দাম: ${BengaliFormatter.formatTaka(liveRate)}/$baseUnit (ইউনিট প্রাইসে আপডেট হবে)",
                        color = BazarTheme.colors.pr,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Input: Date
            AppTextField(
                value = dateStr,
                onValueChange = { dateStr = it },
                label = "তারিখ",
                placeholder = today
            )

            // Save Purchase Button
            Button(
                onClick = {
                    val parsedQty = BengaliFormatter.toLatinDigits(qtyStr).toDoubleOrNull() ?: if (isDirect) 1.0 else 0.0
                    val parsedPrice = BengaliFormatter.toLatinDigits(priceStr).toDoubleOrNull() ?: 0.0
                    if (parsedQty > 0 || isDirect) {
                        onSavePurchase(
                            parsedQty,
                            parsedPrice,
                            dateStr.trim().ifBlank { today },
                            noteStr.trim()
                        )
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BazarTheme.colors.pr,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_purchase_btn")
            ) {
                Text(
                    text = "✓ কেনা সেভ করুন",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            // Purchase History List (if any)
            if (purchases.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = BazarTheme.colors.bd, thickness = 1.dp)

                Text(
                    text = "এ মাসের কেনাকাটার হিসাব (${BengaliFormatter.toBengaliDigits(purchases.size)}টি এন্ট্রি):",
                    color = BazarTheme.colors.tx,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    purchases.forEachIndexed { index, purchase ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(BazarTheme.colors.bg)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val qtyText = if (isDirect) "" else "${BengaliFormatter.formatQuantity(purchase.qty)} ${item.buyUnit} — "
                                val entryRateSuffix = if (!isDirect && purchase.qty > 0) {
                                    val entryRate = PriceCalculator.calculateRateFromRefPrice(purchase.price, purchase.qty, item.buyUnit)
                                    val baseUnit = UnitType.baseUnitOf(item.buyUnit)
                                    " (${BengaliFormatter.formatTaka(entryRate)}/$baseUnit)"
                                } else ""
                                Text(
                                    text = "$qtyText${BengaliFormatter.formatTaka(purchase.price)}$entryRateSuffix",
                                    color = BazarTheme.colors.tx,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "তারিখ: ${BengaliFormatter.toBengaliDigits(purchase.date)}",
                                    color = BazarTheme.colors.mu,
                                    fontSize = 11.sp
                                )
                            }

                            IconButton(
                                onClick = { onDeletePurchase(purchase) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("delete_purchase_${purchase.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "এন্ট্রি মুছুন",
                                    tint = BazarTheme.colors.rd,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
