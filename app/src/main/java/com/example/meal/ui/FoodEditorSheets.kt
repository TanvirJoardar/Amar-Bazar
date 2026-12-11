package com.example.meal.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryEntity
import com.example.data.model.ItemEntity
import com.example.domain.BengaliFormatter
import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodRecipeIngredient
import com.example.meal.data.model.FoodType
import com.example.meal.data.model.IngredientEntity
import com.example.meal.data.model.MealSlot
import com.example.ui.components.AppBottomSheet
import com.example.ui.components.AppDropdown
import com.example.ui.components.AppTextField
import com.example.ui.theme.BazarTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryEditorSheet(
    existingCategory: FoodCategoryEntity?,
    itemCountInCategory: Int,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String, mealSlot: String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var name by remember(existingCategory) { mutableStateOf(existingCategory?.name.orEmpty()) }
    var description by remember(existingCategory) { mutableStateOf(existingCategory?.description.orEmpty()) }
    var mealSlot by remember(existingCategory) { mutableStateOf(existingCategory?.mealSlot ?: MealSlot.LUNCH) }
    var showForceDeleteConfirm by remember { mutableStateOf(false) }

    val slotOptions = listOf(
        MealSlot.BREAKFAST to "সকালের নাস্তা",
        MealSlot.LUNCH to "দুপুর / রাতের খাবার",
        MealSlot.ANY to "যেকোনো বেলা"
    )
    val selectedSlotLabel = slotOptions.find { it.first == mealSlot }?.second ?: slotOptions[1].second

    AppBottomSheet(
        title = if (existingCategory == null) "নতুন খাবার ক্যাটেগরি" else "ক্যাটেগরি সম্পাদনা",
        onDismissRequest = onDismiss,
        onSave = {
            if (name.isNotBlank()) {
                onSave(name.trim(), description.trim(), mealSlot)
            }
        },
        onDelete = if (existingCategory != null && onDelete != null) {
            {
                if (itemCountInCategory > 0) {
                    showForceDeleteConfirm = true
                } else {
                    onDelete()
                }
            }
        } else null
    ) {
        AppTextField(
            value = name,
            onValueChange = { name = it },
            label = "ক্যাটেগরির নাম",
            placeholder = "যেমন: দেশি ভাজি",
            modifier = Modifier
                .fillMaxWidth()
                .testTag("category_name_input")
        )
        Spacer(modifier = Modifier.height(12.dp))
        AppTextField(
            value = description,
            onValueChange = { description = it },
            label = "বিবরণ (ঐচ্ছিক)",
            placeholder = "সংক্ষিপ্ত তথ্য",
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))
        AppDropdown(
            items = slotOptions.map { it.second },
            selectedItem = selectedSlotLabel,
            onItemSelected = { chosen ->
                mealSlot = slotOptions.find { it.second == chosen }?.first ?: MealSlot.ANY
            },
            label = "কোন বেলার জন্য",
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showForceDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showForceDeleteConfirm = false },
            containerColor = BazarTheme.colors.card,
            title = { Text("ক্যাটেগরি মুছবেন?", fontWeight = FontWeight.Bold, color = BazarTheme.colors.tx) },
            text = {
                Text(
                    "এই ক্যাটেগরিতে ${BengaliFormatter.toBengaliDigits(itemCountInCategory.toString())}টি খাবার আছে। ক্যাটেগরি মুছলে সেগুলোও মুছে যাবে।",
                    color = BazarTheme.colors.mu
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showForceDeleteConfirm = false
                    onDelete()
                }) {
                    Text("মুছে ফেলুন", color = BazarTheme.colors.rd, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showForceDeleteConfirm = false }) {
                    Text("বাতিল", color = BazarTheme.colors.tx)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodItemEditorSheet(
    existingItem: FoodItemEntity?,
    categories: List<FoodCategoryEntity>,
    initialCategoryId: Long,
    onDismiss: () -> Unit,
    onSave: (FoodItemEntity) -> Unit,
    onDelete: ((FoodItemEntity) -> Unit)? = null
) {
    var name by remember(existingItem) { mutableStateOf(existingItem?.name.orEmpty()) }
    var categoryId by remember(existingItem) {
        mutableStateOf(existingItem?.categoryId ?: initialCategoryId.takeIf { it > 0 } ?: categories.firstOrNull()?.id ?: 0L)
    }
    var containsFish by remember(existingItem) { mutableStateOf(existingItem?.containsFish ?: false) }
    var containsMeat by remember(existingItem) { mutableStateOf(existingItem?.containsMeat ?: false) }
    var containsEgg by remember(existingItem) { mutableStateOf(existingItem?.containsEgg ?: false) }
    var isBhorta by remember(existingItem) { mutableStateOf(existingItem?.isBhorta ?: false) }
    var isDal by remember(existingItem) { mutableStateOf(existingItem?.isDal ?: false) }
    var isSkinFry by remember(existingItem) { mutableStateOf(existingItem?.isSkinFry ?: false) }
    var isVegetarian by remember(existingItem) { mutableStateOf(existingItem?.isVegetarian ?: true) }
    var isActive by remember(existingItem) { mutableStateOf(existingItem?.isActive ?: true) }

    val selectedCat = categories.find { it.id == categoryId } ?: categories.firstOrNull()

    AppBottomSheet(
        title = if (existingItem == null) "নতুন খাবার যোগ করুন" else "খাবার সম্পাদনা",
        onDismissRequest = onDismiss,
        onSave = {
            if (name.isNotBlank() && selectedCat != null) {
                val computedType = when {
                    isBhorta -> FoodType.BHORTA
                    isDal -> FoodType.DAL
                    containsFish -> FoodType.FISH
                    containsMeat || isSkinFry -> FoodType.MEAT
                    containsEgg -> FoodType.EGG
                    else -> existingItem?.foodType ?: FoodType.CUSTOM
                }
                val vegFlag = !containsFish && !containsMeat && !containsEgg && !isSkinFry && isVegetarian
                onSave(
                    FoodItemEntity(
                        id = existingItem?.id ?: 0L,
                        name = name.trim(),
                        categoryId = selectedCat.id,
                        foodType = computedType,
                        isVegetarian = vegFlag,
                        containsFish = containsFish,
                        containsMeat = containsMeat || isSkinFry,
                        containsEgg = containsEgg,
                        isBhorta = isBhorta,
                        isDal = isDal,
                        isSkinFry = isSkinFry,
                        isActive = isActive
                    )
                )
            }
        },
        onDelete = if (existingItem != null && onDelete != null) {
            { onDelete(existingItem) }
        } else null
    ) {
        AppTextField(
            value = name,
            onValueChange = { name = it },
            label = "খাবারের নাম",
            placeholder = "যেমন: শোল মাছ ভুনা",
            modifier = Modifier
                .fillMaxWidth()
                .testTag("food_name_input")
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (categories.isNotEmpty()) {
            AppDropdown(
                items = categories.map { it.name },
                selectedItem = selectedCat?.name.orEmpty(),
                onItemSelected = { chosenName ->
                    categories.find { it.name == chosenName }?.let { categoryId = it.id }
                },
                label = "ক্যাটেগরি (অন্য ক্যাটেগরিতে সরান)",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        Text(
            text = "পুষ্টি ও নিয়ম বৈশিষ্ট্য (Meal Validation Flags)",
            color = BazarTheme.colors.mu,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))

        FlagCheckRow("মাছ-ভিত্তিক খাবার", containsFish) {
            containsFish = it
            if (it) isVegetarian = false
        }
        FlagCheckRow("মাংস-ভিত্তিক খাবার", containsMeat) {
            containsMeat = it
            if (it) isVegetarian = false
        }
        FlagCheckRow("ডিম-ভিত্তিক খাবার", containsEgg) {
            containsEgg = it
            if (it) isVegetarian = false
        }
        FlagCheckRow("ভর্তা আইটেম", isBhorta) { isBhorta = it }
        FlagCheckRow("ডাল আইটেম", isDal) { isDal = it }
        FlagCheckRow("চামড়া ভাজি (মাংসের দিন নিষিদ্ধ)", isSkinFry) {
            isSkinFry = it
            if (it) isVegetarian = false
        }
        FlagCheckRow("নিরামিষ / সবজি", isVegetarian && !containsFish && !containsMeat && !containsEgg && !isSkinFry) {
            isVegetarian = it
            if (it) {
                containsFish = false
                containsMeat = false
                containsEgg = false
                isSkinFry = false
            }
        }
        FlagCheckRow("মিল প্ল্যানে সক্রিয় রাখুন", isActive) { isActive = it }
    }
}

@Composable
private fun FlagCheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Text(
            text = label,
            color = BazarTheme.colors.tx,
            fontSize = 14.sp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeIngredientEditorSheet(
    foodItem: FoodItemEntity,
    recipeIngredients: List<FoodRecipeIngredient>,
    availableIngredients: List<IngredientEntity> = emptyList(),
    bazarCategoryNames: List<String> = emptyList(),
    bazarCategories: List<CategoryEntity> = emptyList(),
    bazarItems: List<ItemEntity> = emptyList(),
    onDismiss: () -> Unit,
    onAddIngredient: (name: String, category: String, qty: Double, unit: String) -> Unit,
    onUpdateIngredient: (relationId: Long, ingredientId: Long, qty: Double, unit: String) -> Unit,
    onDeleteIngredient: (relationId: Long) -> Unit
) {
    val unitOptions = INGREDIENT_UNIT_OPTIONS
    val bazarItemsByCategoryName = remember(bazarCategories, bazarItems) {
        buildBazarItemsByCategoryName(bazarCategories, bazarItems)
    }
    val hasBazarItemsData = bazarItemsByCategoryName.isNotEmpty()
    val bazarMatchedAvailable = remember(availableIngredients, bazarCategories, bazarItems) {
        filterBazarMatchedIngredients(availableIngredients, bazarCategories, bazarItems)
    }

    val baseCategories = remember(bazarCategories, bazarCategoryNames) {
        if (bazarCategories.isNotEmpty()) {
            bazarCategories.sortedBy { it.sortOrder }
                .map { it.name.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        } else {
            bazarCategoryNames.filter { it.isNotBlank() }.distinct().ifEmpty { DEFAULT_BAZAR_CATEGORY_OPTIONS }
        }
    }
    val defaultCategory = remember(baseCategories) {
        baseCategories.firstOrNull { it == "শাকসবজি" }
            ?: baseCategories.firstOrNull { it == "ডিম" }
            ?: baseCategories.firstOrNull()
            ?: "শাকসবজি"
    }
    val alreadyMappedNamesLower = remember(recipeIngredients) {
        recipeIngredients.map { it.ingredientName.trim().lowercase() }.toSet()
    }
    var ingCategory by remember(defaultCategory) { mutableStateOf(defaultCategory) }
    val itemsInSelectedCategory = remember(ingCategory, bazarItemsByCategoryName, bazarMatchedAvailable, hasBazarItemsData, alreadyMappedNamesLower) {
        val raw = if (hasBazarItemsData) {
            bazarItemsByCategoryName[ingCategory].orEmpty()
                .map { it.name.trim() to it.buyUnit.trim() }
                .filter { it.first.isNotEmpty() }
                .distinctBy { it.first.lowercase() }
        } else {
            bazarMatchedAvailable
                .filter { it.category.equals(ingCategory, ignoreCase = true) }
                .ifEmpty { bazarMatchedAvailable }
                .map { it.name.trim() to it.defaultUnit.trim() }
                .filter { it.first.isNotEmpty() }
                .distinctBy { it.first.lowercase() }
        }
        raw.filter { it.first.lowercase() !in alreadyMappedNamesLower }
    }
    val nameOptions = remember(itemsInSelectedCategory) { itemsInSelectedCategory.map { it.first } }

    var ingName by remember { mutableStateOf("") }
    var ingQty by remember { mutableStateOf("200") }
    var ingUnit by remember { mutableStateOf("গ্রাম") }

    val categoryOptions = remember(baseCategories, ingCategory) {
        (baseCategories + ingCategory).filter { it.isNotBlank() }.distinct()
    }

    AppBottomSheet(
        title = "উপকরণ: ${foodItem.name}",
        onDismissRequest = onDismiss,
        cancelText = "বন্ধ করুন"
    ) {
        Text(
            text = "নিচের উপকরণগুলো ৪ জন পরিবেশনের জন্য (গ্রোসারি ফর্দে সদস্য সংখ্যা অনুযায়ী অটো স্কেল হবে)।",
            color = BazarTheme.colors.mu,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (recipeIngredients.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = BazarTheme.colors.deleteBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "এই খাবারের কোনো উপকরণ এখনো ম্যাপ করা হয়নি।",
                    color = BazarTheme.colors.rd,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            recipeIngredients.forEach { rel ->
                var qtyEdit by remember(rel.relationId, rel.quantity) {
                    mutableStateOf(if (rel.quantity % 1.0 == 0.0) rel.quantity.toInt().toString() else rel.quantity.toString())
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BazarTheme.colors.bg,
                    border = BorderStroke(1.dp, BazarTheme.colors.bd),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rel.ingredientName,
                                color = BazarTheme.colors.tx,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${rel.ingredientCategory} • ${rel.unit}",
                                color = BazarTheme.colors.mu,
                                fontSize = 11.sp
                            )
                        }
                        AppTextField(
                            value = qtyEdit,
                            onValueChange = { txt ->
                                qtyEdit = txt
                                txt.toDoubleOrNull()?.takeIf { it > 0 }?.let { v ->
                                    onUpdateIngredient(rel.relationId, rel.ingredientId, v, rel.unit)
                                }
                            },
                            height = 40.dp,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(0.55f)
                        )
                        IconButton(
                            onClick = { onDeleteIngredient(rel.relationId) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "উপকরণ মুছুন",
                                tint = BazarTheme.colors.rd
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = BazarTheme.colors.bd)

        Text(
            text = "নতুন উপকরণ যোগ করুন",
            color = BazarTheme.colors.tx,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(8.dp))

        AppDropdown(
            items = categoryOptions,
            selectedItem = ingCategory,
            onItemSelected = { chosenCat ->
                ingCategory = chosenCat
                val nextItems = (if (hasBazarItemsData) {
                    bazarItemsByCategoryName[chosenCat].orEmpty()
                        .map { it.name.trim() to it.buyUnit.trim() }
                        .filter { it.first.isNotEmpty() }
                        .distinctBy { it.first.lowercase() }
                } else {
                    bazarMatchedAvailable
                        .filter { it.category.equals(chosenCat, ignoreCase = true) }
                        .map { it.name.trim() to it.defaultUnit.trim() }
                        .filter { it.first.isNotEmpty() }
                        .distinctBy { it.first.lowercase() }
                }).filter { it.first.lowercase() !in alreadyMappedNamesLower }
                val firstItem = nextItems.firstOrNull()
                ingName = firstItem?.first.orEmpty()
                if (firstItem != null && firstItem.second in unitOptions) {
                    ingUnit = firstItem.second
                }
            },
            label = "বাজার ক্যাটেগরি",
            modifier = Modifier
                .fillMaxWidth()
                .testTag("recipe_ing_category_dropdown")
        )
        Spacer(modifier = Modifier.height(8.dp))
        val emptyDropdownLabel = "এই ক্যাটাগরিতে কোনো আইটেম নেই"
        val effectiveNameOptions = nameOptions
        val displayedName = when {
            ingName.isNotBlank() && effectiveNameOptions.any { it.equals(ingName, ignoreCase = true) } ->
                effectiveNameOptions.first { it.equals(ingName, ignoreCase = true) }
            effectiveNameOptions.isNotEmpty() -> effectiveNameOptions.first()
            else -> emptyDropdownLabel
        }
        AppDropdown(
            items = if (effectiveNameOptions.isNotEmpty()) effectiveNameOptions else listOf(emptyDropdownLabel),
            selectedItem = displayedName,
            onItemSelected = { chosenName ->
                if (chosenName != emptyDropdownLabel) {
                    ingName = chosenName
                    val unitFromList = itemsInSelectedCategory.firstOrNull { it.first == chosenName }?.second
                    if (unitFromList != null && unitFromList in unitOptions) {
                        ingUnit = unitFromList
                    }
                }
            },
            label = "উপকরণের নাম (তালিকা থেকে)",
            modifier = Modifier
                .fillMaxWidth()
                .testTag("recipe_ing_name_dropdown")
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(
                value = ingQty,
                onValueChange = { ingQty = it },
                label = "পরিমাণ",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .weight(1f)
                    .testTag("recipe_ing_qty_input")
            )
            AppDropdown(
                items = unitOptions,
                selectedItem = ingUnit,
                onItemSelected = { ingUnit = it },
                label = "একক",
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = {
                val parsed = ingQty.toDoubleOrNull() ?: 0.0
                val chosenName = if (ingName.isNotBlank()) ingName.trim() else effectiveNameOptions.firstOrNull().orEmpty()
                val allowedNames = (effectiveNameOptions + bazarMatchedAvailable.map { it.name.trim() })
                    .filter { it.isNotEmpty() }
                val isAllowed = allowedNames.any { it.equals(chosenName, ignoreCase = true) }
                if (isAllowed && parsed > 0.0) {
                    onAddIngredient(chosenName, ingCategory, parsed, ingUnit)
                    ingName = ""
                    ingQty = "100"
                }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BazarTheme.colors.pr, contentColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("recipe_ing_add_btn")
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text("উপকরণ যোগ করুন", fontWeight = FontWeight.Bold)
        }
    }
}
