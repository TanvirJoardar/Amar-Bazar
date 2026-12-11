package com.example.meal.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryEntity
import com.example.data.model.ItemEntity
import com.example.domain.BengaliFormatter
import com.example.meal.data.model.FoodRecipeIngredient
import com.example.meal.data.model.IngredientEntity
import com.example.ui.components.AppBottomSheet
import com.example.ui.components.AppCard
import com.example.ui.components.AppDropdown
import com.example.ui.components.AppTextField
import com.example.ui.theme.BazarTheme

internal val INGREDIENT_UNIT_OPTIONS = listOf(
    "গ্রাম", "কেজি", "মিলি", "লিটার", "পিস", "প্যাকেট", "খাচি", "বস্তা"
)

internal val DEFAULT_BAZAR_CATEGORY_OPTIONS = listOf(
    "মসলা", "ডাল ও চাল", "তেল-চিনি-লবণ", "মাছ", "মাংস", "ডিম", "শাকসবজি", "নাস্তা", "পরিষ্কার সামগ্রী", "অন্যান্য"
)

private const val EMPTY_BAZAR_ITEMS_LABEL = "এই ক্যাটাগরিতে কোনো বাজার আইটেম নেই"
private const val ALL_BAZAR_ITEMS_ADDED_LABEL = "সব বাজার আইটেম ইতোমধ্যে যুক্ত আছে"

internal fun filterBazarMatchedIngredients(
    ingredients: List<IngredientEntity>,
    bazarCategories: List<CategoryEntity>,
    bazarItems: List<ItemEntity>
): List<IngredientEntity> {
    if (bazarCategories.isEmpty() || bazarItems.isEmpty()) return ingredients
    val catNameById = bazarCategories.associate { it.id to it.name.trim() }
    val validPairs = mutableSetOf<Pair<String, String>>()
    for (item in bazarItems) {
        val catName = catNameById[item.categoryId]?.takeIf { it.isNotEmpty() } ?: continue
        val itemName = item.name.trim().takeIf { it.isNotEmpty() } ?: continue
        val catLower = catName.lowercase()
        val itemLower = itemName.lowercase()
        validPairs.add(catLower to itemLower)
        if (catLower == "মাছ") {
            if (itemLower.endsWith(" মাছ")) {
                validPairs.add(catLower to itemLower.removeSuffix(" মাছ").trim())
            } else {
                validPairs.add(catLower to "$itemLower মাছ")
            }
        }
    }
    return ingredients.filter { ing ->
        val ingCat = ing.category.trim().lowercase()
        val ingName = ing.name.trim().lowercase()
        (ingCat to ingName) in validPairs || (ingCat == "মাছ" && (
            (ingCat to ingName.removeSuffix(" মাছ").trim()) in validPairs ||
            (ingCat to "$ingName মাছ") in validPairs
        ))
    }
}

internal fun buildBazarItemsByCategoryName(
    bazarCategories: List<CategoryEntity>,
    bazarItems: List<ItemEntity>
): Map<String, List<ItemEntity>> {
    if (bazarCategories.isEmpty() || bazarItems.isEmpty()) return emptyMap()
    val catNameById = bazarCategories.associate { it.id to it.name.trim() }
    return bazarItems
        .sortedBy { it.sortOrder }
        .groupBy { item -> catNameById[item.categoryId].orEmpty().trim() }
        .filterKeys { it.isNotEmpty() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IngredientManagementSection(
    ingredients: List<IngredientEntity>,
    recipeIngredients: List<FoodRecipeIngredient>,
    bazarCategories: List<CategoryEntity> = emptyList(),
    bazarItems: List<ItemEntity> = emptyList(),
    onAddIngredient: (name: String, category: String, defaultUnit: String) -> Unit,
    onUpdateIngredient: (IngredientEntity) -> Unit,
    onDeleteIngredient: (IngredientEntity) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("সব") }
    var showAddSheet by remember { mutableStateOf(false) }
    var ingredientToEdit by remember { mutableStateOf<IngredientEntity?>(null) }
    var ingredientToDelete by remember { mutableStateOf<IngredientEntity?>(null) }

    val usageCountByIngredientId = remember(recipeIngredients) {
        recipeIngredients.groupBy { it.ingredientId }.mapValues { (_, list) ->
            list.map { it.foodItemId }.distinct().size
        }
    }

    val bazarCategoryNames = remember(bazarCategories) {
        if (bazarCategories.isNotEmpty()) {
            bazarCategories.sortedBy { it.sortOrder }
                .map { it.name.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        } else {
            DEFAULT_BAZAR_CATEGORY_OPTIONS
        }
    }

    val bazarItemsByCategoryName = remember(bazarCategories, bazarItems) {
        buildBazarItemsByCategoryName(bazarCategories, bazarItems)
    }

    val visibleMasterIngredients = remember(ingredients, bazarCategories, bazarItems) {
        filterBazarMatchedIngredients(ingredients, bazarCategories, bazarItems)
    }

    val categoryFilters = remember(bazarCategoryNames, visibleMasterIngredients, bazarCategories) {
        if (bazarCategories.isNotEmpty()) {
            listOf("সব") + bazarCategoryNames
        } else {
            val dynamic = visibleMasterIngredients.map { it.category.trim() }.filter { it.isNotEmpty() }
            listOf("সব") + (bazarCategoryNames + dynamic).distinct()
        }
    }
    val activeCategoryFilter = if (selectedCategory in categoryFilters) selectedCategory else "সব"

    val filteredIngredients = remember(visibleMasterIngredients, searchQuery, activeCategoryFilter) {
        val q = searchQuery.trim()
        visibleMasterIngredients.filter { ing ->
            val matchesCat = activeCategoryFilter == "সব" || ing.category.equals(activeCategoryFilter, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                ing.name.contains(q, ignoreCase = true) ||
                ing.category.contains(q, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Header + Search + Category Filter + Add Button
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BazarTheme.colors.pr2,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Kitchen,
                            contentDescription = null,
                            tint = BazarTheme.colors.pr,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "মাস্টার উপকরণের তালিকা (${BengaliFormatter.toBengaliDigits(visibleMasterIngredients.size.toString())}টি)",
                                color = BazarTheme.colors.pr,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "বাজারের তালিকার ক্যাটাগরি ও আইটেম থেকেই উপকরণ দেখানো ও যুক্ত করা যাবে।",
                                color = BazarTheme.colors.tx,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                AppTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "উপকরণ খুঁজুন (যেমন: আলু, পেঁয়াজ, রসুন, তেল)...",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ingredient_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categoryFilters.forEach { cat ->
                        FilterChip(
                            selected = activeCategoryFilter == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BazarTheme.colors.pr2,
                                selectedLabelColor = BazarTheme.colors.pr
                            ),
                            modifier = Modifier.testTag("ingredient_category_chip_$cat")
                        )
                    }
                }

                Button(
                    onClick = { showAddSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BazarTheme.colors.pr,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_master_ingredient_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("নতুন উপকরণ যোগ করুন", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        if (filteredIngredients.isEmpty()) {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "এই ক্যাটাগরিতে কোনো উপকরণ পাওয়া যায়নি",
                        color = BazarTheme.colors.tx,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "'নতুন উপকরণ যোগ করুন' বাটনে চাপ দিয়ে বাজার লিস্টের আইটেম থেকে যোগ করুন।",
                        color = BazarTheme.colors.mu,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            filteredIngredients.forEach { ing ->
                val usedCount = usageCountByIngredientId[ing.id] ?: 0
                AppCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("master_ingredient_card_${ing.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = ing.name,
                                color = BazarTheme.colors.tx,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = BazarTheme.colors.bg
                                ) {
                                    Text(
                                        text = ing.category,
                                        color = BazarTheme.colors.mu,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = BazarTheme.colors.pr2
                                ) {
                                    Text(
                                        text = "একক: ${ing.defaultUnit}",
                                        color = BazarTheme.colors.pr,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (usedCount > 0) BazarTheme.colors.bg else BazarTheme.colors.deleteBg
                                ) {
                                    Text(
                                        text = if (usedCount > 0) {
                                            "${BengaliFormatter.toBengaliDigits(usedCount.toString())}টি খাবারে যুক্ত"
                                        } else {
                                            "এখনো যুক্ত নয়"
                                        },
                                        color = if (usedCount > 0) BazarTheme.colors.tx else BazarTheme.colors.rd,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { ingredientToEdit = ing },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("edit_master_ingredient_${ing.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "${ing.name} সম্পাদনা",
                                tint = BazarTheme.colors.mu,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = { ingredientToDelete = ing },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_master_ingredient_${ing.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "${ing.name} মুছুন",
                                tint = BazarTheme.colors.rd,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        val preferredCategory = activeCategoryFilter.takeIf { it != "সব" }
        MasterIngredientEditorSheet(
            existing = null,
            initialCategory = preferredCategory,
            bazarCategoryNames = bazarCategoryNames,
            bazarItemsByCategoryName = bazarItemsByCategoryName,
            existingIngredients = visibleMasterIngredients,
            allIngredientNamesLower = ingredients.map { it.name.trim().lowercase() }.toSet(),
            onDismiss = { showAddSheet = false },
            onSave = { name, category, defaultUnit ->
                onAddIngredient(name, category, defaultUnit)
                showAddSheet = false
            }
        )
    }

    ingredientToEdit?.let { editing ->
        MasterIngredientEditorSheet(
            existing = editing,
            initialCategory = editing.category,
            bazarCategoryNames = bazarCategoryNames,
            bazarItemsByCategoryName = bazarItemsByCategoryName,
            existingIngredients = visibleMasterIngredients,
            allIngredientNamesLower = ingredients.map { it.name.trim().lowercase() }.toSet(),
            onDismiss = { ingredientToEdit = null },
            onSave = { name, category, defaultUnit ->
                onUpdateIngredient(
                    editing.copy(
                        name = name,
                        category = category,
                        defaultUnit = defaultUnit
                    )
                )
                ingredientToEdit = null
            }
        )
    }

    ingredientToDelete?.let { target ->
        val usedCount = usageCountByIngredientId[target.id] ?: 0
        AlertDialog(
            onDismissRequest = { ingredientToDelete = null },
            containerColor = BazarTheme.colors.card,
            title = { Text("উপকরণ মুছবেন?", fontWeight = FontWeight.Bold, color = BazarTheme.colors.tx) },
            text = {
                Text(
                    text = if (usedCount > 0) {
                        "'${target.name}' বর্তমানে ${BengaliFormatter.toBengaliDigits(usedCount.toString())}টি খাবারের রেসিপিতে যুক্ত আছে। মুছলে সেসব রেসিপি থেকেও সরে যাবে।"
                    } else {
                        "'${target.name}' উপকরণের তালিকা থেকে মুছে যাবে।"
                    },
                    color = BazarTheme.colors.mu
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteIngredient(target)
                        ingredientToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_master_ingredient_btn")
                ) {
                    Text("মুছে ফেলুন", color = BazarTheme.colors.rd, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { ingredientToDelete = null }) {
                    Text("বাতিল", color = BazarTheme.colors.tx)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MasterIngredientEditorSheet(
    existing: IngredientEntity?,
    initialCategory: String?,
    bazarCategoryNames: List<String>,
    bazarItemsByCategoryName: Map<String, List<ItemEntity>>,
    existingIngredients: List<IngredientEntity>,
    allIngredientNamesLower: Set<String>,
    onDismiss: () -> Unit,
    onSave: (name: String, category: String, defaultUnit: String) -> Unit
) {
    val categoryOptions = remember(bazarCategoryNames, existing) {
        if (existing != null && existing.category.isNotBlank() && existing.category !in bazarCategoryNames) {
            (bazarCategoryNames + existing.category).distinct()
        } else {
            bazarCategoryNames
        }
    }

    val defaultCat = remember(categoryOptions, initialCategory) {
        initialCategory?.takeIf { it in categoryOptions }
            ?: categoryOptions.firstOrNull { it == "শাকসবজি" }
            ?: categoryOptions.firstOrNull { it == "ডিম" }
            ?: categoryOptions.firstOrNull()
            ?: "শাকসবজি"
    }

    var category by remember(existing, defaultCat) { mutableStateOf(existing?.category?.takeIf { it in categoryOptions } ?: defaultCat) }

    val hasBazarItemsData = bazarItemsByCategoryName.isNotEmpty()
    val rawItemsInCategory = remember(category, bazarItemsByCategoryName, existingIngredients, hasBazarItemsData) {
        if (hasBazarItemsData) {
            bazarItemsByCategoryName[category].orEmpty()
                .map { it.name.trim() to it.buyUnit.trim() }
                .filter { it.first.isNotEmpty() }
                .distinctBy { it.first.lowercase() }
        } else {
            existingIngredients
                .filter { it.category.equals(category, ignoreCase = true) }
                .map { it.name.trim() to it.defaultUnit.trim() }
                .filter { it.first.isNotEmpty() }
                .distinctBy { it.first.lowercase() }
        }
    }

    val itemsInCategory = remember(rawItemsInCategory, existing, allIngredientNamesLower) {
        if (existing != null) {
            rawItemsInCategory.filter { (itemName, _) ->
                itemName.equals(existing.name, ignoreCase = true) ||
                    itemName.lowercase() !in allIngredientNamesLower
            }
        } else {
            rawItemsInCategory.filter { (itemName, _) ->
                itemName.lowercase() !in allIngredientNamesLower
            }
        }
    }

    val nameOptions = remember(itemsInCategory) { itemsInCategory.map { it.first } }

    val initialName = remember(existing, nameOptions) {
        if (existing != null && existing.name in nameOptions) {
            existing.name
        } else {
            nameOptions.firstOrNull().orEmpty()
        }
    }

    var name by remember(existing, category) { mutableStateOf(initialName) }
    var defaultUnit by remember(existing, category) {
        val bazarUnit = itemsInCategory.firstOrNull { it.first == initialName }?.second
        val resolved = existing?.defaultUnit
            ?: bazarUnit?.takeIf { it in INGREDIENT_UNIT_OPTIONS }
            ?: "গ্রাম"
        mutableStateOf(resolved)
    }

    val unitOptions = remember(defaultUnit) {
        (INGREDIENT_UNIT_OPTIONS + defaultUnit).filter { it.isNotBlank() }.distinct()
    }

    val isValidSelectedName = name.isNotBlank() && nameOptions.any { it.equals(name, ignoreCase = true) }

    AppBottomSheet(
        title = if (existing == null) "নতুন উপকরণ যোগ" else "উপকরণ সম্পাদনা",
        onDismissRequest = onDismiss,
        onSave = {
            if (isValidSelectedName) {
                onSave(name.trim(), category, defaultUnit)
            }
        }
    ) {
        AppDropdown(
            items = categoryOptions,
            selectedItem = category,
            onItemSelected = { chosenCat ->
                category = chosenCat
                val nextRawItems = if (hasBazarItemsData) {
                    bazarItemsByCategoryName[chosenCat].orEmpty()
                        .map { it.name.trim() to it.buyUnit.trim() }
                        .filter { it.first.isNotEmpty() }
                        .distinctBy { it.first.lowercase() }
                } else {
                    existingIngredients
                        .filter { it.category.equals(chosenCat, ignoreCase = true) }
                        .map { it.name.trim() to it.defaultUnit.trim() }
                        .filter { it.first.isNotEmpty() }
                        .distinctBy { it.first.lowercase() }
                }
                val nextSelectable = if (existing != null) {
                    nextRawItems.filter { (itemName, _) ->
                        itemName.equals(existing.name, ignoreCase = true) ||
                            itemName.lowercase() !in allIngredientNamesLower
                    }
                } else {
                    nextRawItems.filter { (itemName, _) ->
                        itemName.lowercase() !in allIngredientNamesLower
                    }
                }
                val picked = nextSelectable.firstOrNull()?.first.orEmpty()
                name = picked
                val unitFromBazar = nextSelectable.firstOrNull { it.first == picked }?.second
                if (unitFromBazar != null && unitFromBazar in INGREDIENT_UNIT_OPTIONS) {
                    defaultUnit = unitFromBazar
                }
            },
            label = "বাজার ক্যাটেগরি",
            modifier = Modifier
                .fillMaxWidth()
                .testTag("master_ing_category_dropdown")
        )
        Spacer(modifier = Modifier.height(10.dp))
        val emptyStateLabel = if (rawItemsInCategory.isEmpty()) {
            EMPTY_BAZAR_ITEMS_LABEL
        } else {
            ALL_BAZAR_ITEMS_ADDED_LABEL
        }
        AppDropdown(
            items = if (nameOptions.isNotEmpty()) nameOptions else listOf(emptyStateLabel),
            selectedItem = if (nameOptions.isNotEmpty() && name in nameOptions) name else emptyStateLabel,
            onItemSelected = { chosenName ->
                if (chosenName != EMPTY_BAZAR_ITEMS_LABEL && chosenName != ALL_BAZAR_ITEMS_ADDED_LABEL) {
                    name = chosenName
                    val unitFromBazar = itemsInCategory.firstOrNull { it.first == chosenName }?.second
                    if (unitFromBazar != null && unitFromBazar in INGREDIENT_UNIT_OPTIONS) {
                        defaultUnit = unitFromBazar
                    }
                }
            },
            label = "উপকরণের নাম (বাজার লিস্ট থেকে)",
            modifier = Modifier
                .fillMaxWidth()
                .testTag("master_ing_name_dropdown")
        )
        if (rawItemsInCategory.isEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "এই ক্যাটাগরিতে বাজার লিস্টের কোনো আইটেম নেই। বাজারের তালিকা থেকে আইটেম যোগ করুন।",
                color = BazarTheme.colors.rd,
                fontSize = 11.sp
            )
        } else if (nameOptions.isEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "এই ক্যাটাগরির সব বাজার আইটেম ইতোমধ্যে উপকরণের তালিকায় যুক্ত আছে।",
                color = BazarTheme.colors.mu,
                fontSize = 11.sp
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        AppDropdown(
            items = unitOptions,
            selectedItem = defaultUnit,
            onItemSelected = { defaultUnit = it },
            label = "ডিফল্ট একক",
            modifier = Modifier
                .fillMaxWidth()
                .testTag("master_ing_unit_dropdown")
        )
    }
}
