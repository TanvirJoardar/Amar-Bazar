package com.example.ui.unit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryEntity
import com.example.data.model.ItemEntity
import com.example.data.model.ItemPurchaseEntity
import com.example.domain.BengaliFormatter
import com.example.domain.PriceCalculator
import com.example.domain.UnitType
import com.example.ui.components.AppCard
import com.example.ui.components.AppDropdown
import com.example.ui.components.AppTextField
import com.example.ui.theme.BazarTheme
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

@Composable
fun UnitPriceScreen(
    categories: List<CategoryEntity>,
    items: List<ItemEntity>,
    purchases: List<ItemPurchaseEntity> = emptyList(),
    onUpdateItemPrice: (
        item: ItemEntity,
        newPrice: Double,
        newRefQty: Double,
        newRefUnit: String,
        newBuyUnit: String,
        newBuyQty: Double
    ) -> Unit
) {
    var selectedFilterUnit by remember { mutableStateOf("সব আইটেম") }
    val filterOptions = remember { listOf("সব আইটেম") + UnitType.ALL_UNITS }
    var expandedCategoryId by remember { mutableStateOf<Long?>(null) }

    val filteredItems = remember(items, selectedFilterUnit) {
        if (selectedFilterUnit == "সব আইটেম") {
            items
        } else {
            items.filter { it.refUnit == selectedFilterUnit }
        }
    }

    val categorizedSections = remember(categories, filteredItems) {
        val grouped = filteredItems.groupBy { it.categoryId }
        val knownSections = categories.mapNotNull { category ->
            val catItems = grouped[category.id].orEmpty()
            if (catItems.isEmpty()) null else category to catItems
        }
        val knownIds = categories.map { it.id }.toSet()
        val orphanItems = filteredItems.filter { it.categoryId !in knownIds }
        if (orphanItems.isNotEmpty()) {
            knownSections + (CategoryEntity(id = -1L, name = "অন্যান্য", emoji = "📦", sortOrder = Int.MAX_VALUE) to orphanItems)
        } else {
            knownSections
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .widthIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Filter Card
        item {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ইউনিটের ধরন (ফিল্টার)",
                        color = BazarTheme.colors.mu,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )

                    AppDropdown(
                        items = filterOptions,
                        selectedItem = selectedFilterUnit,
                        onItemSelected = { selectedFilterUnit = it }
                    )

                    val countBengali = BengaliFormatter.toBengaliDigits(filteredItems.size)
                    Text(
                        text = "${countBengali}টি আইটেম — প্রতি ১ এককের দাম ও মাসের প্রয়োজন দিন",
                        color = BazarTheme.colors.mu,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Category-wise sections
        if (categorizedSections.isEmpty()) {
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "এই ফিল্টারে কোনো আইটেম নেই",
                        color = BazarTheme.colors.mu,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            items(categorizedSections, key = { it.first.id }) { (category, categoryItems) ->
                val isExpanded = expandedCategoryId == category.id

                AppCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unit_category_card_${category.id}"),
                    padding = 0.dp
                ) {
                    Column {
                        // Category Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    expandedCategoryId = if (isExpanded) null else category.id
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("unit_category_header_${category.id}"),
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
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${BengaliFormatter.toBengaliDigits(categoryItems.size)}টি",
                                    color = BazarTheme.colors.mu,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Icon(
                                    imageVector = if (isExpanded) {
                                        Icons.Default.KeyboardArrowDown
                                    } else {
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight
                                    },
                                    contentDescription = if (isExpanded) "বন্ধ করুন" else "খুলুন",
                                    tint = BazarTheme.colors.mu,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            Column {
                                HorizontalDivider(color = BazarTheme.colors.bd, thickness = 1.dp)
                                categoryItems.forEachIndexed { index, item ->
                                    val itemPurchases = remember(purchases, item.id) {
                                        purchases.filter { it.itemId == item.id }
                                    }
                                    UnitPriceItemRow(
                                        item = item,
                                        purchases = itemPurchases,
                                        onCommitChange = { price, refQty, refUnit, buyUnit, buyQty ->
                                            onUpdateItemPrice(item, price, refQty, refUnit, buyUnit, buyQty)
                                        }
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

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

private fun formatEditableDecimal(value: Double): String {
    val rounded = Math.round(value)
    if (Math.abs(value - rounded) < 0.0001) {
        return rounded.toString()
    }
    val df = DecimalFormat("#.####", DecimalFormatSymbols(Locale.US))
    return df.format(value)
}

@Composable
private fun UnitPriceItemRow(
    item: ItemEntity,
    purchases: List<ItemPurchaseEntity> = emptyList(),
    onCommitChange: (
        newPrice: Double,
        newRefQty: Double,
        newRefUnit: String,
        newBuyUnit: String,
        newBuyQty: Double
    ) -> Unit
) {
    val isDirect = UnitType.isDirect(item.refUnit)
    // Always compute the price for 1 unit of item.refUnit
    val displayedUnitPrice = remember(item.rate, item.refUnit) {
        PriceCalculator.calculateRefPrice(item.rate, 1.0, item.refUnit)
    }

    var priceText by remember(item.id) {
        mutableStateOf(formatEditableDecimal(displayedUnitPrice))
    }
    var monthlyQtyText by remember(item.id) {
        mutableStateOf(if (isDirect) "1" else formatEditableDecimal(item.buyQty))
    }
    var isPriceFocused by remember(item.id) { mutableStateOf(false) }
    var isQtyFocused by remember(item.id) { mutableStateOf(false) }

    // Sync local input text when external state changes (e.g. from Talika or unit dropdown), without clobbering active typing
    LaunchedEffect(displayedUnitPrice, isPriceFocused) {
        if (!isPriceFocused) {
            val currentParsed = BengaliFormatter.toLatinDigits(priceText).toDoubleOrNull()
            if (currentParsed == null || Math.abs(currentParsed - displayedUnitPrice) > 0.001) {
                priceText = formatEditableDecimal(displayedUnitPrice)
            }
        }
    }

    LaunchedEffect(item.buyQty, isDirect, isQtyFocused) {
        if (!isDirect && !isQtyFocused) {
            val currentParsed = BengaliFormatter.toLatinDigits(monthlyQtyText).toDoubleOrNull()
            if (currentParsed == null || Math.abs(currentParsed - item.buyQty) > 0.0001) {
                monthlyQtyText = formatEditableDecimal(item.buyQty)
            }
        }
    }

    val focusManager = LocalFocusManager.current

    val commitValues = {
        val parsedPrice = BengaliFormatter.toLatinDigits(priceText).toDoubleOrNull() ?: displayedUnitPrice
        val parsedMonthlyQty = if (isDirect) {
            1.0
        } else {
            BengaliFormatter.toLatinDigits(monthlyQtyText).toDoubleOrNull() ?: item.buyQty
        }
        onCommitChange(parsedPrice, 1.0, item.refUnit, item.buyUnit, parsedMonthlyQty)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.disabled) 0.45f else 1f)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("unit_card_${item.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
            // Card header: name left; right: ৳rate / baseUnit
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.name,
                    color = BazarTheme.colors.tx,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                val rateHeader = remember(item.rate, item.refUnit, isDirect) {
                    if (isDirect) {
                        BengaliFormatter.formatTaka(item.rate)
                    } else {
                        val baseUnit = UnitType.baseUnitOf(item.refUnit)
                        "${BengaliFormatter.formatTaka(item.rate)} /$baseUnit"
                    }
                }

                Text(
                    text = rateHeader,
                    color = BazarTheme.colors.pr,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Row 1: Unit Dropdown + Price for 1 Unit
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                AppDropdown(
                    items = UnitType.ALL_UNITS,
                    selectedItem = item.refUnit,
                    label = "একক",
                    onItemSelected = { newUnit ->
                        if (newUnit != item.refUnit) {
                            focusManager.clearFocus()
                            val currentUnitPrice = BengaliFormatter.toLatinDigits(priceText).toDoubleOrNull()
                            val currentRate = if (currentUnitPrice != null && currentUnitPrice >= 0) {
                                PriceCalculator.calculateRateFromRefPrice(currentUnitPrice, 1.0, item.refUnit)
                            } else {
                                item.rate
                            }
                            val currentMonthlyQty = BengaliFormatter.toLatinDigits(monthlyQtyText)
                                .toDoubleOrNull() ?: item.buyQty
                            val changeResult = PriceCalculator.handleUnitChange(
                                newUnit = newUnit,
                                currentRate = currentRate,
                                currentRefQty = 1.0,
                                currentRefUnit = item.refUnit,
                                currentBuyQty = currentMonthlyQty,
                                currentBuyUnit = item.buyUnit
                            )
                            val newOneUnitPrice = PriceCalculator.calculateRefPrice(
                                changeResult.newRate,
                                1.0,
                                changeResult.newRefUnit
                            )
                            priceText = formatEditableDecimal(newOneUnitPrice)
                            onCommitChange(
                                newOneUnitPrice,
                                1.0,
                                changeResult.newRefUnit,
                                changeResult.newBuyUnit,
                                changeResult.newBuyQty
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("unit_dropdown_${item.id}")
                )

                AppTextField(
                    value = priceText,
                    label = if (isDirect) "মাসের মোট টাকা (৳)" else "১ ${item.refUnit}-এর দাম (৳)",
                    onValueChange = { input ->
                        priceText = input
                        val parsed = BengaliFormatter.toLatinDigits(input).toDoubleOrNull()
                        if (parsed != null && parsed >= 0) {
                            val currentMonthlyQty = if (isDirect) {
                                1.0
                            } else {
                                BengaliFormatter.toLatinDigits(monthlyQtyText).toDoubleOrNull() ?: item.buyQty
                            }
                            onCommitChange(parsed, 1.0, item.refUnit, item.buyUnit, currentMonthlyQty)
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = if (isDirect) ImeAction.Done else ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        commitValues()
                        focusManager.clearFocus()
                    }),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { isPriceFocused = it.isFocused }
                        .testTag("unit_price_input_${item.id}")
                )
            }

            // Row 2: Monthly needed quantity + Live monthly estimated cost (hidden for DIRECT)
            if (!isDirect) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    AppTextField(
                        value = monthlyQtyText,
                        label = "মাসের প্রয়োজন (${item.buyUnit})",
                        onValueChange = { input ->
                            monthlyQtyText = input
                            val parsedQty = BengaliFormatter.toLatinDigits(input).toDoubleOrNull()
                            if (parsedQty != null && parsedQty >= 0) {
                                val currentPrice = BengaliFormatter.toLatinDigits(priceText).toDoubleOrNull()
                                    ?: displayedUnitPrice
                                onCommitChange(currentPrice, 1.0, item.refUnit, item.buyUnit, parsedQty)
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = {
                            commitValues()
                            focusManager.clearFocus()
                        }),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { isQtyFocused = it.isFocused }
                            .testTag("unit_monthly_qty_input_${item.id}")
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "মাসের মোট হিসাব",
                            color = BazarTheme.colors.mu,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BazarTheme.colors.pr2.copy(alpha = 0.6f))
                                .border(1.dp, BazarTheme.colors.bd, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = BengaliFormatter.formatTaka(item.estimated),
                                color = BazarTheme.colors.pr,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (purchases.isNotEmpty()) {
                val totalBoughtQty = remember(purchases) { purchases.sumOf { it.qty } }
                val totalSpent = remember(purchases) { purchases.sumOf { it.price } }
                val remQty = if (isDirect) 0.0 else maxOf(0.0, item.buyQty - totalBoughtQty)
                val infoText = if (isDirect) {
                    "ইতিমধ্যে কেনা হয়েছে: ${BengaliFormatter.formatTaka(totalSpent)}"
                } else if (remQty <= 0.0001) {
                    "সম্পূর্ণ কেনা হয়েছে: ${BengaliFormatter.formatQuantity(totalBoughtQty)} ${item.buyUnit} (মোট ${BengaliFormatter.formatTaka(totalSpent)})"
                } else {
                    val baseUnit = UnitType.baseUnitOf(item.buyUnit)
                    "আগের কেনা: ${BengaliFormatter.formatQuantity(totalBoughtQty)} ${item.buyUnit} (${BengaliFormatter.formatTaka(totalSpent)}) · বাকি ${BengaliFormatter.formatQuantity(remQty)} ${item.buyUnit} @ ${BengaliFormatter.formatTaka(item.rate)}/$baseUnit"
                }
                Text(
                    text = infoText,
                    color = BazarTheme.colors.mu,
                    fontSize = 11.sp
                )
            }
    }
}
