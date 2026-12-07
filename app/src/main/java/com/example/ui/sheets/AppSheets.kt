@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.ui.sheets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryEntity
import com.example.data.model.ItemEntity
import com.example.data.model.ItemPurchaseEntity
import com.example.domain.BengaliFormatter
import com.example.domain.PriceCalculator
import com.example.domain.UnitType
import com.example.ui.components.AppBottomSheet
import com.example.ui.components.AppCard
import com.example.ui.components.AppDropdown
import com.example.ui.components.AppTextField
import com.example.ui.theme.BazarTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ItemEditSheet(
    item: ItemEntity,
    categories: List<CategoryEntity>,
    purchases: List<ItemPurchaseEntity> = emptyList(),
    onOpenRecordPurchase: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (ItemEntity) -> Unit,
    onDelete: (ItemEntity) -> Unit
) {
    var name by remember { mutableStateOf(item.name) }
    var buyQtyStr by remember { mutableStateOf(if (UnitType.isDirect(item.buyUnit)) "1" else item.buyQty.toString().removeSuffix(".0")) }
    var selectedUnit by remember { mutableStateOf(item.buyUnit) }
    var actualPriceStr by remember(item.id, purchases) {
        mutableStateOf(
            if (purchases.isNotEmpty()) {
                ""
            } else {
                item.actualPrice?.let {
                    if (Math.abs(it - item.estimated) < 0.01) "" else it.toString().removeSuffix(".0")
                } ?: ""
            }
        )
    }
    var selectedCategoryId by remember { mutableStateOf(item.categoryId) }

    val compatibleUnits = remember(item.refUnit) {
        UnitType.getCompatibleUnits(item.refUnit)
    }

    val totalBought = remember(purchases) { purchases.sumOf { it.qty } }
    val totalSpent = remember(purchases) { purchases.sumOf { it.price } }
    val parsedBuyQty = BengaliFormatter.toLatinDigits(buyQtyStr).toDoubleOrNull() ?: item.buyQty
    val currentEstimated = PriceCalculator.calculateEffectiveMonthlyCost(
        currentRate = item.rate,
        buyQty = parsedBuyQty,
        buyUnit = selectedUnit,
        purchases = purchases.map { it.qty to it.price }
    )
    val formattedEstimated = BengaliFormatter.formatTaka(currentEstimated)

    val selectedCategory = categories.find { it.id == selectedCategoryId } ?: categories.firstOrNull()
    val categoryNames = categories.map { "${it.emoji} ${it.name}" }
    val currentCategoryDisplay = selectedCategory?.let { "${it.emoji} ${it.name}" } ?: ""

    val isDirect = UnitType.isDirect(selectedUnit)
    val remainingQty = remember(parsedBuyQty, totalBought, isDirect) {
        if (isDirect) 1.0 else maxOf(0.0, parsedBuyQty - totalBought)
    }

    val parsedActualPreview = BengaliFormatter.toLatinDigits(actualPriceStr).toDoubleOrNull()

    AppBottomSheet(
        title = "আইটেম",
        onDismissRequest = onDismiss,
        onSave = {
            if (name.isNotBlank()) {
                val actual = BengaliFormatter.toLatinDigits(actualPriceStr).toDoubleOrNull()
                val updated = item.copy(
                    name = name.trim(),
                    buyQty = if (UnitType.isDirect(selectedUnit)) 1.0 else parsedBuyQty,
                    buyUnit = selectedUnit,
                    estimated = currentEstimated,
                    actualPrice = actual,
                    categoryId = selectedCategoryId
                )
                onSave(updated)
            }
        },
        onDelete = { onDelete(item) }
    ) {
        // কেনাকাটার অগ্রগতি কার্ড
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = BazarTheme.colors.bg,
            padding = 10.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "কেনাকাটার অগ্রগতি",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = BazarTheme.colors.tx
                    )
                    if (onOpenRecordPurchase != null) {
                        Text(
                            text = "＋ কেনা যোগ করুন",
                            color = BazarTheme.colors.pr,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clickable(onClick = onOpenRecordPurchase)
                                .testTag("open_record_purchase_link")
                        )
                    }
                }

                if (purchases.isNotEmpty()) {
                    val totalCost = if (isDirect) maxOf(item.rate, totalSpent) else currentEstimated
                    Text(
                        text = if (isDirect) {
                            "${BengaliFormatter.formatTaka(totalCost)}-র মধ্যে ${BengaliFormatter.formatTaka(totalSpent)} খরচ (${BengaliFormatter.toBengaliDigits(purchases.size)}টি এন্ট্রি)"
                        } else {
                            "${BengaliFormatter.formatQuantity(parsedBuyQty)} $selectedUnit-র মধ্যে ${BengaliFormatter.formatQuantity(totalBought)} $selectedUnit কেনা · ${BengaliFormatter.formatTaka(totalCost)}-র মধ্যে ${BengaliFormatter.formatTaka(totalSpent)} কেনা হয়েছে"
                        },
                        color = BazarTheme.colors.mu,
                        fontSize = 12.sp
                    )
                } else {
                    Text(
                        text = "এখনো কোনো কেনাকাটার এন্ট্রি নেই",
                        color = BazarTheme.colors.mu,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        // 1. নাম
        AppTextField(
            value = name,
            onValueChange = { name = it },
            label = "নাম",
            placeholder = "আইটেমের নাম"
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 2. কতটুকু কিনবেন (পরিমাণ) - ignored if DIRECT
        if (!UnitType.isDirect(selectedUnit)) {
            AppTextField(
                value = buyQtyStr,
                onValueChange = { buyQtyStr = it },
                label = "কতটুকু কিনবেন (পরিমাণ)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )

            Spacer(modifier = Modifier.height(14.dp))
        }

        // 3. একক
        AppDropdown(
            items = compatibleUnits,
            selectedItem = selectedUnit,
            onItemSelected = { selectedUnit = it },
            label = "একক"
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 4. হিসাবকৃত দাম (৳) — ইউনিট ট্যাব থেকে অটো, এডিট যাবে না
        AppTextField(
            value = formattedEstimated,
            onValueChange = {},
            label = "হিসাবকৃত দাম (৳) — ইউনিট ট্যাব ও কেনাকাটা থেকে অটো",
            enabled = false
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 5. আসল দাম (৳) — দাম বদলালে এখানে লিখুন (ইউনিট দামও আপডেট হবে)
        AppTextField(
            value = actualPriceStr,
            onValueChange = { actualPriceStr = it },
            label = "আসল দাম (৳) — দাম বদলালে এখানে লিখুন (ইউনিট দাম আপডেট হবে)",
            placeholder = "যেমন: ১২০",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )

        if (parsedActualPreview != null && parsedActualPreview > 0) {
            val previewRate = if (purchases.isEmpty()) {
                PriceCalculator.calculateRateFromRefPrice(parsedActualPreview, parsedBuyQty, selectedUnit)
            } else if (!isDirect && remainingQty > 0.0001 && parsedActualPreview > totalSpent) {
                PriceCalculator.calculateRateFromRefPrice(parsedActualPreview - totalSpent, remainingQty, selectedUnit)
            } else if (isDirect) {
                maxOf(parsedActualPreview, totalSpent)
            } else {
                PriceCalculator.calculateRateFromRefPrice(parsedActualPreview, parsedBuyQty, selectedUnit)
            }
            val baseUnit = UnitType.baseUnitOf(selectedUnit)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isDirect) {
                    "নতুন ইউনিট দাম: ${BengaliFormatter.formatTaka(previewRate)} (ইউনিট ট্যাবে আপডেট হবে)"
                } else {
                    "নতুন ইউনিট দাম: ${BengaliFormatter.formatTaka(previewRate)}/$baseUnit (ইউনিট ট্যাবে আপডেট হবে)"
                },
                color = BazarTheme.colors.pr,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 6. সেকশন
        AppDropdown(
            items = categoryNames,
            selectedItem = currentCategoryDisplay,
            onItemSelected = { sel ->
                val match = categories.find { "${it.emoji} ${it.name}" == sel }
                if (match != null) {
                    selectedCategoryId = match.id
                }
            },
            label = "সেকশন"
        )
    }
}

@Composable
fun NewItemSheet(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (categoryId: Long, name: String, unit: String, pricePerUnit: Double, buyQty: Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedUnit by remember { mutableStateOf(UnitType.ALL_UNITS.first()) }
    var pricePerUnitStr by remember { mutableStateOf("") }
    var buyQtyStr by remember { mutableStateOf("1") }
    var selectedCategoryId by remember { mutableStateOf(categories.firstOrNull()?.id ?: 1L) }

    val categoryNames = categories.map { "${it.emoji} ${it.name}" }
    val selectedCategory = categories.find { it.id == selectedCategoryId } ?: categories.firstOrNull()
    val currentCategoryDisplay = selectedCategory?.let { "${it.emoji} ${it.name}" } ?: ""

    AppBottomSheet(
        title = "নতুন আইটেম",
        onDismissRequest = onDismiss,
        onSave = {
            val latinPrice = BengaliFormatter.toLatinDigits(pricePerUnitStr).toDoubleOrNull() ?: 0.0
            val latinQty = BengaliFormatter.toLatinDigits(buyQtyStr).toDoubleOrNull() ?: 1.0
            if (name.isNotBlank()) {
                onSave(
                    selectedCategoryId,
                    name.trim(),
                    selectedUnit,
                    latinPrice,
                    if (UnitType.isDirect(selectedUnit)) 1.0 else latinQty
                )
            }
        }
    ) {
        // 1. নাম
        AppTextField(
            value = name,
            onValueChange = { name = it },
            label = "নাম",
            placeholder = "যেমন: আলু"
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 2. একক (all 9 units)
        AppDropdown(
            items = UnitType.ALL_UNITS,
            selectedItem = selectedUnit,
            onItemSelected = { selectedUnit = it },
            label = "একক"
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 3. ১ একক-এর দাম (৳) — সরাসরি টাকা হলে মোট
        AppTextField(
            value = pricePerUnitStr,
            onValueChange = { pricePerUnitStr = it },
            label = "১ একক-এর দাম (৳) — সরাসরি টাকা হলে মোট",
            placeholder = "যেমন: ৫০",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 4. কতটুকু কিনবেন (পরিমাণ) (ignored for DIRECT)
        if (!UnitType.isDirect(selectedUnit)) {
            AppTextField(
                value = buyQtyStr,
                onValueChange = { buyQtyStr = it },
                label = "কতটুকু কিনবেন (পরিমাণ)",
                placeholder = "১",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )

            Spacer(modifier = Modifier.height(14.dp))
        }

        // 5. সেকশন
        AppDropdown(
            items = categoryNames,
            selectedItem = currentCategoryDisplay,
            onItemSelected = { sel ->
                val match = categories.find { "${it.emoji} ${it.name}" == sel }
                if (match != null) {
                    selectedCategoryId = match.id
                }
            },
            label = "সেকশন"
        )
    }
}

@Composable
fun ExtraExpenseSheet(
    onDismiss: () -> Unit,
    onSave: (title: String, amount: Double, date: String) -> Unit
) {
    val today = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
    var title by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf(today) }

    AppBottomSheet(
        title = "অতিরিক্ত খরচ",
        onDismissRequest = onDismiss,
        onSave = {
            val amount = BengaliFormatter.toLatinDigits(amountStr).toDoubleOrNull() ?: 0.0
            if (title.isNotBlank() && amount > 0.0) {
                onSave(title.trim(), amount, dateStr.trim().ifBlank { today })
            }
        }
    ) {
        // 1. কী কারণে?
        AppTextField(
            value = title,
            onValueChange = { title = it },
            label = "কী কারণে?",
            placeholder = "যেমন: মিষ্টি, ফলমূল"
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 2. টাকা (৳)
        AppTextField(
            value = amountStr,
            onValueChange = { amountStr = it },
            label = "টাকা (৳)",
            placeholder = "যেমন: ২৫০",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 3. তারিখ
        AppTextField(
            value = dateStr,
            onValueChange = { dateStr = it },
            label = "তারিখ",
            placeholder = "yyyy-MM-dd"
        )
    }
}

@Composable
fun BudgetSheet(
    currentBudget: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var budgetStr by remember {
        mutableStateOf(currentBudget.toLong().toString())
    }

    AppBottomSheet(
        title = "মাসের বাজেট",
        onDismissRequest = onDismiss,
        onSave = {
            val budget = BengaliFormatter.toLatinDigits(budgetStr).toDoubleOrNull() ?: currentBudget
            onSave(budget)
        }
    ) {
        AppTextField(
            value = budgetStr,
            onValueChange = { budgetStr = it },
            label = "বাজেট (৳)",
            placeholder = "যেমন: ২০০০০",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
    }
}

@Composable
fun NewCategorySheet(
    onDismiss: () -> Unit,
    onSave: (name: String, emoji: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("📦") }

    AppBottomSheet(
        title = "নতুন ক্যাটেগরি",
        onDismissRequest = onDismiss,
        onSave = {
            if (name.isNotBlank()) {
                onSave(name.trim(), emoji.trim().ifBlank { "📦" })
            }
        }
    ) {
        AppTextField(
            value = name,
            onValueChange = { name = it },
            label = "নাম",
            placeholder = "ক্যাটেগরির নাম"
        )

        Spacer(modifier = Modifier.height(14.dp))

        AppTextField(
            value = emoji,
            onValueChange = { emoji = it },
            label = "ইমোজি",
            placeholder = "📦"
        )
    }
}

@Composable
fun EditCategorySheet(
    category: CategoryEntity,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (CategoryEntity) -> Unit,
    onDelete: (CategoryEntity) -> Unit
) {
    var name by remember { mutableStateOf(category.name) }
    var emoji by remember { mutableStateOf(category.emoji) }
    var showDeleteErrorDialog by remember { mutableStateOf(false) }

    if (showDeleteErrorDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteErrorDialog = false },
            title = {
                Text(
                    text = "সতর্কতা",
                    color = BazarTheme.colors.rd,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = "এই ক্যাটেগরিতে আইটেম আছে। আগে আইটেমগুলো অন্য ক্যাটেগরিতে সরান।",
                    color = BazarTheme.colors.tx,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showDeleteErrorDialog = false }) {
                    Text("ঠিক আছে", color = BazarTheme.colors.pr, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = BazarTheme.colors.card
        )
    }

    AppBottomSheet(
        title = "ক্যাটেগরি এডিট",
        onDismissRequest = onDismiss,
        onSave = {
            if (name.isNotBlank()) {
                onSave(category.copy(name = name.trim(), emoji = emoji.trim().ifBlank { "📦" }))
            }
        },
        onDelete = {
            if (canDelete) {
                onDelete(category)
            } else {
                showDeleteErrorDialog = true
            }
        }
    ) {
        AppTextField(
            value = name,
            onValueChange = { name = it },
            label = "নাম",
            placeholder = "ক্যাটেগরির নাম"
        )

        Spacer(modifier = Modifier.height(14.dp))

        AppTextField(
            value = emoji,
            onValueChange = { emoji = it },
            label = "ইমোজি",
            placeholder = "📦"
        )
    }
}
