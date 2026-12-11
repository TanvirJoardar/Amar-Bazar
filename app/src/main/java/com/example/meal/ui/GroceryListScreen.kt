package com.example.meal.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryEntity
import com.example.data.model.ItemEntity
import com.example.domain.BengaliFormatter
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodRecipeIngredient
import com.example.meal.data.model.GroceryListItemEntity
import com.example.meal.data.model.IngredientEntity
import com.example.meal.data.model.MealPlanEntity
import com.example.meal.domain.MealCalendarHelper
import com.example.ui.components.AppBottomSheet
import com.example.ui.components.AppCard
import com.example.ui.components.AppCheckBox
import com.example.ui.components.AppDropdown
import com.example.ui.components.AppTextField
import com.example.ui.theme.BazarTheme

private enum class GroceryFilter(val label: String) {
    ALL("সব"),
    PENDING("বাকি"),
    COMPLETED("কেনা হয়েছে")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroceryListScreen(
    selectedMonth: Int,
    selectedYear: Int,
    currentPlan: MealPlanEntity?,
    groceryUiState: GroceryUiState,
    groceryItems: List<GroceryListItemEntity>,
    recipeIngredients: List<FoodRecipeIngredient>,
    availableIngredients: List<IngredientEntity> = emptyList(),
    bazarCategories: List<CategoryEntity> = emptyList(),
    bazarItems: List<ItemEntity> = emptyList(),
    onSelectWeek: (Int) -> Unit,
    onChangeServings: (Int) -> Unit,
    onRefreshList: () -> Unit,
    onTogglePurchased: (GroceryListItemEntity) -> Unit,
    onUpdateQty: (GroceryListItemEntity, Double) -> Unit,
    onAddCustomItem: (name: String, cat: String, qty: Double, unit: String) -> Unit,
    onDeleteItem: (GroceryListItemEntity) -> Unit,
    onResetPurchased: () -> Unit,
    onPrepareBazarTransfer: () -> Unit,
    onConfirmBazarTransfer: (updateExisting: Boolean) -> Unit,
    onDismissBazarTransfer: () -> Unit,
    onAddIngredientToFood: (foodId: Long, name: String, category: String, qty: Double, unit: String) -> Unit,
    onUpdateFoodIngredient: (relId: Long, foodId: Long, ingId: Long, qty: Double, unit: String) -> Unit,
    onDeleteFoodIngredient: (relId: Long) -> Unit,
    onNavigateToMealPlan: () -> Unit
) {
    var filter by remember { mutableStateOf(GroceryFilter.ALL) }
    var itemQtyEditing by remember { mutableStateOf<GroceryListItemEntity?>(null) }
    var showAddCustomSheet by remember { mutableStateOf(false) }
    var missingFoodToMap by remember { mutableStateOf<FoodItemEntity?>(null) }
    var updateExistingInBazar by remember { mutableStateOf(true) }
    var isMissingDishesExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(currentPlan?.id, groceryUiState.selectedWeekNumber) {
        if (currentPlan != null && groceryItems.isEmpty() && !groceryUiState.isRefreshing) {
            onRefreshList()
        }
    }

    val weekRanges = remember(selectedMonth, selectedYear) {
        MealCalendarHelper.weekRangesForMonth(selectedMonth, selectedYear)
    }

    val filteredItems = remember(groceryItems, filter) {
        when (filter) {
            GroceryFilter.ALL -> groceryItems
            GroceryFilter.PENDING -> groceryItems.filter { !it.isPurchased }
            GroceryFilter.COMPLETED -> groceryItems.filter { it.isPurchased }
        }
    }
    val groupedByCategory = remember(filteredItems) {
        filteredItems.groupBy { it.categoryName }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (currentPlan == null) {
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp)
                    ) {
                        Text("আগে একটি মাসিক মিল প্ল্যান তৈরি করুন", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            "মিল প্ল্যান থেকে স্বয়ংক্রিয়ভাবে সাপ্তাহিক এবং মাসিক গ্রোসারি ফর্দ তৈরি হয়।",
                            color = BazarTheme.colors.mu,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = onNavigateToMealPlan,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BazarTheme.colors.pr, contentColor = Color.White),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("মিল প্ল্যানে যান", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // Scope Selector (Week 1..5 or Monthly) + Serving Size Stepper
        item {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        weekRanges.forEach { w ->
                            FilterChip(
                                selected = groceryUiState.selectedWeekNumber == w.weekNumber,
                                onClick = { onSelectWeek(w.weekNumber) },
                                label = { Text("সপ্তাহ ${BengaliFormatter.toBengaliDigits(w.weekNumber.toString())}", fontSize = 12.sp) }
                            )
                        }
                        FilterChip(
                            selected = groceryUiState.selectedWeekNumber == 0,
                            onClick = { onSelectWeek(0) },
                            label = { Text("সম্পূর্ণ মাস", fontSize = 12.sp) },
                            modifier = Modifier.testTag("grocery_monthly_chip")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("সদস্য / পরিবেশন সংখ্যা", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("রেসিপি পরিমাণ অটো স্কেল হবে", color = BazarTheme.colors.mu, fontSize = 11.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { onChangeServings(groceryUiState.servings - 1) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(40.dp).testTag("servings_minus_btn")
                            ) { Text("−", fontWeight = FontWeight.Bold, fontSize = 16.sp) }

                            Text(
                                text = BengaliFormatter.toBengaliDigits(groceryUiState.servings.toString()),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )

                            OutlinedButton(
                                onClick = { onChangeServings(groceryUiState.servings + 1) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(40.dp).testTag("servings_plus_btn")
                            ) { Text("+", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onRefreshList,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("প্ল্যান থেকে রিফ্রেশ", fontSize = 12.sp)
                        }
                        Button(
                            onClick = onPrepareBazarTransfer,
                            enabled = groceryItems.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BazarTheme.colors.pr, contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("add_to_bazar_btn")
                        ) {
                            Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("বাজার তালিকায় যোগ", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    groceryUiState.transferMessage?.let { msg ->
                        Text(msg, color = BazarTheme.colors.pr, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Missing Recipe Dish Warning Banner (Collapsed by default, expandable)
        if (groceryUiState.missingDishes.isNotEmpty()) {
            item {
                AppCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("missing_dishes_card"),
                    backgroundColor = BazarTheme.colors.deleteBg,
                    borderColor = BazarTheme.colors.rd.copy(alpha = 0.4f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { isMissingDishesExpanded = !isMissingDishesExpanded }
                                .testTag("missing_dishes_toggle_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = BazarTheme.colors.rd,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    "উপকরণ ম্যাপ করা দরকার (${BengaliFormatter.toBengaliDigits(groceryUiState.missingDishes.size.toString())}টি খাবার)",
                                    color = BazarTheme.colors.rd,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Icon(
                                imageVector = if (isMissingDishesExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (isMissingDishesExpanded) "সংকুচিত করুন" else "প্রসারিত করুন",
                                tint = BazarTheme.colors.rd,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        AnimatedVisibility(visible = isMissingDishesExpanded) {
                            Column(
                                modifier = Modifier.testTag("missing_dishes_list_content"),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                HorizontalDivider(color = BazarTheme.colors.rd.copy(alpha = 0.25f))
                                groceryUiState.missingDishes.forEach { m ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "• ${m.foodItem.name} (${BengaliFormatter.toBengaliDigits(m.occurrences.toString())} বার)",
                                            fontSize = 12.sp,
                                            color = BazarTheme.colors.tx,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = { missingFoodToMap = m.foodItem }) {
                                            Text("উপকরণ যোগ", color = BazarTheme.colors.pr, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Filter & Utility Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GroceryFilter.entries.forEach { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.label, fontSize = 11.sp) }
                        )
                    }
                }
                Row {
                    TextButton(onClick = { showAddCustomSheet = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("অতিরিক্ত", fontSize = 12.sp)
                    }
                    TextButton(onClick = onResetPurchased) {
                        Text("রিসেট", color = BazarTheme.colors.mu, fontSize = 12.sp)
                    }
                }
            }
        }

        // Category-grouped Grocery Rows
        groupedByCategory.forEach { (categoryName, itemsInCat) ->
            item(key = "cat_$categoryName") {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            text = categoryName,
                            color = BazarTheme.colors.pr,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        itemsInCat.forEachIndexed { idx, gItem ->
                            if (idx > 0) HorizontalDivider(color = BazarTheme.colors.bd.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AppCheckBox(
                                    checked = gItem.isPurchased,
                                    onCheckedChange = { onTogglePurchased(gItem) }
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { itemQtyEditing = gItem }
                                ) {
                                    Text(
                                        text = gItem.itemName,
                                        color = if (gItem.isPurchased) BazarTheme.colors.mu else BazarTheme.colors.tx,
                                        textDecoration = if (gItem.isPurchased) TextDecoration.LineThrough else TextDecoration.None,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                    val qtyDisplay = if (gItem.quantity % 1.0 == 0.0) {
                                        gItem.quantity.toInt().toString()
                                    } else {
                                        String.format("%.2f", gItem.quantity).trimEnd('0').trimEnd('.')
                                    }
                                    Text(
                                        text = "${BengaliFormatter.toBengaliDigits(qtyDisplay)} ${gItem.unit} (ট্যাপ করে বদলান)",
                                        color = BazarTheme.colors.mu,
                                        fontSize = 12.sp
                                    )
                                }
                                IconButton(onClick = { onDeleteItem(gItem) }, modifier = Modifier.size(38.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "মুছুন", tint = BazarTheme.colors.rd, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Inline Qty Edit Dialog
    itemQtyEditing?.let { editing ->
        var qtyInput by remember(editing) { mutableStateOf(editing.quantity.toString()) }
        AlertDialog(
            onDismissRequest = { itemQtyEditing = null },
            containerColor = BazarTheme.colors.card,
            title = { Text("${editing.itemName} (${editing.unit})", fontWeight = FontWeight.Bold) },
            text = {
                AppTextField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it },
                    label = "নতুন পরিমাণ",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    qtyInput.toDoubleOrNull()?.takeIf { it > 0.0 }?.let { v -> onUpdateQty(editing, v) }
                    itemQtyEditing = null
                }) { Text("আপডেট", color = BazarTheme.colors.pr, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { itemQtyEditing = null }) { Text("বাতিল") } }
        )
    }

    // Add Custom Grocery Item Sheet
    if (showAddCustomSheet) {
        var cName by remember { mutableStateOf("") }
        var cCat by remember { mutableStateOf("অতিরিক্ত") }
        var cQty by remember { mutableStateOf("1") }
        var cUnit by remember { mutableStateOf("পিস") }
        AppBottomSheet(
            title = "অতিরিক্ত গ্রোসারি আইটেম",
            onDismissRequest = { showAddCustomSheet = false },
            onSave = {
                val q = cQty.toDoubleOrNull() ?: 0.0
                if (cName.isNotBlank() && q > 0.0) {
                    onAddCustomItem(cName.trim(), cCat, q, cUnit)
                    showAddCustomSheet = false
                }
            }
        ) {
            AppTextField(value = cName, onValueChange = { cName = it }, label = "আইটেমের নাম", modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(
                    value = cQty,
                    onValueChange = { cQty = it },
                    label = "পরিমাণ",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                AppDropdown(
                    items = listOf("কেজি", "গ্রাম", "লিটার", "মিলি", "পিস", "প্যাকেট"),
                    selectedItem = cUnit,
                    onItemSelected = { cUnit = it },
                    label = "একক",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Bazar Transfer Confirmation Preview Dialog
    groceryUiState.transferPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissBazarTransfer,
            containerColor = BazarTheme.colors.card,
            title = { Text("বাজার তালিকায় যোগ করুন", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("• নতুন আইটেম যোগ হবে: ${BengaliFormatter.toBengaliDigits(preview.itemsToInsert.size.toString())}টি")
                    Text("• বিদ্যমান আইটেমে পরিমাণ যোগ: ${BengaliFormatter.toBengaliDigits(preview.itemsToUpdate.size.toString())}টি")
                    if (preview.incompatibleMatches.isNotEmpty()) {
                        Text(
                            "• ভিন্ন এককের কারণে স্কিপ হবে: ${BengaliFormatter.toBengaliDigits(preview.incompatibleMatches.size.toString())}টি",
                            color = BazarTheme.colors.rd,
                            fontSize = 12.sp
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = updateExistingInBazar, onCheckedChange = { updateExistingInBazar = it })
                        Text("বিদ্যমান আইটেমের পরিমাণ আপডেট করুন", fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onConfirmBazarTransfer(updateExistingInBazar) },
                    modifier = Modifier.testTag("confirm_bazar_transfer_btn")
                ) {
                    Text("নিশ্চিত করুন", color = BazarTheme.colors.pr, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = onDismissBazarTransfer) { Text("বাতিল") } }
        )
    }

    // Missing Dish Recipe Quick Editor Sheet
    missingFoodToMap?.let { dish ->
        val latestRecipe = recipeIngredients.filter { it.foodItemId == dish.id }
        val bazarCategoryNames = remember(bazarCategories) {
            bazarCategories.sortedBy { it.sortOrder }.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct()
        }
        RecipeIngredientEditorSheet(
            foodItem = dish,
            recipeIngredients = latestRecipe,
            availableIngredients = availableIngredients,
            bazarCategoryNames = bazarCategoryNames,
            bazarCategories = bazarCategories,
            bazarItems = bazarItems,
            onDismiss = {
                missingFoodToMap = null
                onRefreshList()
            },
            onAddIngredient = { name, cat, qty, unit -> onAddIngredientToFood(dish.id, name, cat, qty, unit) },
            onUpdateIngredient = { relId, ingId, qty, unit -> onUpdateFoodIngredient(relId, dish.id, ingId, qty, unit) },
            onDeleteIngredient = { relId -> onDeleteFoodIngredient(relId) }
        )
    }
}
