package com.example.meal.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryEntity
import com.example.data.model.ItemEntity
import com.example.domain.BengaliFormatter
import com.example.meal.data.model.CategoryType
import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodRecipeIngredient
import com.example.meal.data.model.FoodType
import com.example.meal.data.model.IngredientEntity
import com.example.meal.data.model.MealSlot
import com.example.ui.components.AppCard
import com.example.ui.components.AppTextField
import com.example.ui.theme.BazarTheme

enum class FoodManagementSubTab(val label: String) {
    CHECKLIST("খাবার চেকলিস্ট"),
    MAPPING("ম্যাপিং"),
    INGREDIENTS("উপকরণের তালিকা")
}

private enum class FoodFilterMode(val label: String) {
    ALL("সব"),
    ACTIVE("নির্বাচিত"),
    INACTIVE("অনির্বাচিত")
}

private enum class MainMealSection(val label: String) {
    ALL("সব বিভাগ"),
    BREAKFAST("সকালের খাবার"),
    LUNCH("দুপুরের খাবার")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoodManagementScreen(
    categories: List<FoodCategoryEntity>,
    foods: List<FoodItemEntity>,
    recipeIngredients: List<FoodRecipeIngredient>,
    ingredients: List<IngredientEntity> = emptyList(),
    bazarCategories: List<CategoryEntity> = emptyList(),
    bazarItems: List<ItemEntity> = emptyList(),
    curryFishMappings: Map<Long, Set<Long>> = emptyMap(),
    initialSubTab: FoodManagementSubTab = FoodManagementSubTab.CHECKLIST,
    onAddCategory: (name: String, desc: String, mealSlot: String) -> Unit,
    onRenameCategory: (FoodCategoryEntity, String, String) -> Unit,
    onDeleteCategory: (FoodCategoryEntity) -> Unit,
    onAddFood: (FoodItemEntity) -> Unit,
    onUpdateFood: (FoodItemEntity) -> Unit,
    onDeleteFood: (FoodItemEntity) -> Unit,
    onToggleFoodActive: (FoodItemEntity) -> Unit,
    onSetAllFoodsActive: ((Boolean) -> Unit)? = null,
    onUpdateCurryFishMapping: (curryFoodId: Long, allowedFishIds: Set<Long>) -> Unit = { _, _ -> },
    onAddIngredientToFood: (foodId: Long, name: String, category: String, qty: Double, unit: String) -> Unit,
    onUpdateIngredient: (relationId: Long, foodId: Long, ingredientId: Long, qty: Double, unit: String) -> Unit,
    onDeleteIngredient: (relationId: Long) -> Unit,
    onAddMasterIngredient: (name: String, category: String, defaultUnit: String) -> Unit = { _, _, _ -> },
    onUpdateMasterIngredient: (IngredientEntity) -> Unit = {},
    onDeleteMasterIngredient: (IngredientEntity) -> Unit = {}
) {
    var activeSubTab by remember(initialSubTab) { mutableStateOf(initialSubTab) }
    var searchQuery by remember { mutableStateOf("") }
    var mappingSearchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(FoodFilterMode.ALL) }
    var selectedSection by remember { mutableStateOf(MainMealSection.ALL) }
    var expandedCategoryIds by remember { mutableStateOf(setOf<Long>()) }
    var expandedMappingCurryIds by remember { mutableStateOf(setOf<Long>()) }

    var showFilterSection by remember { mutableStateOf(false) }
    var showAddSection by remember { mutableStateOf(false) }

    var showNewCategorySheet by remember { mutableStateOf(false) }
    var categoryToEdit by remember { mutableStateOf<FoodCategoryEntity?>(null) }
    var showNewFoodSheet by remember { mutableStateOf(false) }
    var preselectedCategoryId by remember { mutableStateOf(0L) }
    var foodToEdit by remember { mutableStateOf<FoodItemEntity?>(null) }
    var foodForRecipeEdit by remember { mutableStateOf<FoodItemEntity?>(null) }

    val recipesByFoodId = remember(recipeIngredients) {
        recipeIngredients.groupBy { it.foodItemId }
    }

    val filteredFoodsByCategory = remember(foods, searchQuery, filterMode) {
        val q = searchQuery.trim()
        foods.filter { item ->
            val matchesQuery = q.isEmpty() ||
                item.name.contains(q, ignoreCase = true) ||
                item.itemCode.contains(q, ignoreCase = true)
            val matchesFilter = when (filterMode) {
                FoodFilterMode.ALL -> true
                FoodFilterMode.ACTIVE -> item.isActive
                FoodFilterMode.INACTIVE -> !item.isActive
            }
            matchesQuery && matchesFilter
        }.groupBy { it.categoryId }
    }

    val breakfastCategories = remember(categories) {
        categories.filter { it.mealSlot == MealSlot.BREAKFAST }
    }
    val lunchCategories = remember(categories) {
        categories.filter { it.mealSlot != MealSlot.BREAKFAST }
    }
    val breakfastCatIds = remember(breakfastCategories) { breakfastCategories.map { it.id }.toSet() }
    val lunchCatIds = remember(lunchCategories) { lunchCategories.map { it.id }.toSet() }

    val curryCatIds = remember(categories) {
        categories.filter { it.categoryType == CategoryType.LUNCH_CURRY }.map { it.id }.toSet()
    }
    val fishCatIds = remember(categories) {
        categories.filter { it.categoryType == CategoryType.LUNCH_FISH }.map { it.id }.toSet()
    }
    val curryItems = remember(foods, curryCatIds) {
        foods.filter { it.categoryId in curryCatIds || it.foodType == FoodType.CURRY }
    }
    val filteredCurryItems = remember(curryItems, mappingSearchQuery) {
        val q = mappingSearchQuery.trim()
        if (q.isEmpty()) curryItems
        else curryItems.filter {
            it.name.contains(q, ignoreCase = true) || it.itemCode.contains(q, ignoreCase = true)
        }
    }
    val fishItems = remember(foods, fishCatIds) {
        foods.filter { it.categoryId in fishCatIds || it.foodType == FoodType.FISH }
    }

    val totalCount = foods.size
    val selectedTotalCount = foods.count { it.isActive }
    val bTotal = foods.count { it.categoryId in breakfastCatIds }
    val bActive = foods.count { it.categoryId in breakfastCatIds && it.isActive }
    val lTotal = foods.count { it.categoryId in lunchCatIds }
    val lActive = foods.count { it.categoryId in lunchCatIds && it.isActive }

    val visibleIngredientCount = remember(ingredients, bazarCategories, bazarItems) {
        filterBazarMatchedIngredients(ingredients, bazarCategories, bazarItems).size
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
    ) {
        // Pinned 3-subsection selector: ১. খাবার চেকলিস্ট | ২. ম্যাপিং | ৩. উপকরণের তালিকা
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(14.dp),
            color = BazarTheme.colors.card,
            border = androidx.compose.foundation.BorderStroke(1.dp, BazarTheme.colors.bd),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FoodManagementSubTab.entries.forEach { tab ->
                    val labelText = when (tab) {
                        FoodManagementSubTab.CHECKLIST -> "${tab.label} (${BengaliFormatter.toBengaliDigits(selectedTotalCount.toString())})"
                        FoodManagementSubTab.MAPPING -> "${tab.label} (${BengaliFormatter.toBengaliDigits(curryItems.size.toString())})"
                        FoodManagementSubTab.INGREDIENTS -> "${tab.label} (${BengaliFormatter.toBengaliDigits(visibleIngredientCount.toString())})"
                    }
                    FilterChip(
                        selected = activeSubTab == tab,
                        onClick = { activeSubTab = tab },
                        label = {
                            Text(
                                text = labelText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BazarTheme.colors.pr,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("food_subtab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("food_checklist_list"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (activeSubTab) {
                FoodManagementSubTab.CHECKLIST -> {
                    item(key = "checklist_controls") {
                        AppCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Toggle buttons for Filter and Add
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showFilterSection = !showFilterSection },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = if (showFilterSection) BazarTheme.colors.pr2 else Color.Transparent,
                                            contentColor = BazarTheme.colors.pr
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("food_filter_toggle_btn")
                                    ) {
                                        Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text(if (showFilterSection) "ফিল্টার লুকান" else "ফিল্টার", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }

                                    OutlinedButton(
                                        onClick = { showAddSection = !showAddSection },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = if (showAddSection) BazarTheme.colors.pr2 else Color.Transparent,
                                            contentColor = BazarTheme.colors.pr
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("food_add_toggle_btn")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text(if (showAddSection) "যোগ করা লুকান" else "যোগ করুন", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                // Filter Section (Hidden by default)
                                if (showFilterSection) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = BazarTheme.colors.pr2,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = BazarTheme.colors.pr,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "নির্বাচিত: ${BengaliFormatter.toBengaliDigits(selectedTotalCount.toString())}/${BengaliFormatter.toBengaliDigits(totalCount.toString())}টি — টিক দেওয়া খাবারেই প্ল্যান তৈরি হবে।",
                                                    color = BazarTheme.colors.pr,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        // Bulk Select / Unselect All
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    if (onSetAllFoodsActive != null) {
                                                        onSetAllFoodsActive(true)
                                                    } else {
                                                        foods.filter { !it.isActive }.forEach { onToggleFoodActive(it) }
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("checklist_select_all_btn")
                                            ) {
                                                Text("সব Select", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BazarTheme.colors.pr)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    if (onSetAllFoodsActive != null) {
                                                        onSetAllFoodsActive(false)
                                                    } else {
                                                        foods.filter { it.isActive }.forEach { onToggleFoodActive(it) }
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("checklist_clear_all_btn")
                                            ) {
                                                Text("সব Unselect", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BazarTheme.colors.rd)
                                            }
                                        }

                                        // Meal slot filter
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            MainMealSection.entries.forEach { sec ->
                                                val chipTitle = when (sec) {
                                                    MainMealSection.ALL -> "${sec.label} (${BengaliFormatter.toBengaliDigits(selectedTotalCount.toString())})"
                                                    MainMealSection.BREAKFAST -> "${sec.label} (${BengaliFormatter.toBengaliDigits(bActive.toString())}/${BengaliFormatter.toBengaliDigits(bTotal.toString())})"
                                                    MainMealSection.LUNCH -> "${sec.label} (${BengaliFormatter.toBengaliDigits(lActive.toString())}/${BengaliFormatter.toBengaliDigits(lTotal.toString())})"
                                                }
                                                FilterChip(
                                                    selected = selectedSection == sec,
                                                    onClick = { selectedSection = sec },
                                                    label = { Text(chipTitle, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = BazarTheme.colors.pr,
                                                        selectedLabelColor = Color.White
                                                    ),
                                                    modifier = Modifier.testTag("food_section_${sec.name.lowercase()}")
                                                )
                                            }
                                        }

                                        AppTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            placeholder = "খাবার খুঁজুন (যেমন: রুই, ভর্তা, পরোটা, C20)...",
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("food_search_input")
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FoodFilterMode.entries.forEach { mode ->
                                                FilterChip(
                                                    selected = filterMode == mode,
                                                    onClick = { filterMode = mode },
                                                    label = { Text(mode.label, fontSize = 12.sp) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = BazarTheme.colors.pr2,
                                                        selectedLabelColor = BazarTheme.colors.pr
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }

                                // Add Section (Hidden by default)
                                if (showAddSection) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { showNewCategorySheet = true },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("add_food_category_btn")
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.size(4.dp))
                                            Text("নতুন বিভাগ", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        Button(
                                            onClick = {
                                                val fallbackCat = when (selectedSection) {
                                                    MainMealSection.BREAKFAST -> breakfastCategories.firstOrNull()?.id
                                                    MainMealSection.LUNCH -> lunchCategories.firstOrNull()?.id
                                                    else -> categories.firstOrNull()?.id
                                                }
                                                preselectedCategoryId = expandedCategoryIds.firstOrNull() ?: fallbackCat ?: 0L
                                                showNewFoodSheet = true
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = BazarTheme.colors.pr, contentColor = Color.White),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("add_food_item_btn")
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.size(4.dp))
                                            Text("নতুন খাবার", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ১. সকালের খাবার
                    if ((selectedSection == MainMealSection.ALL || selectedSection == MainMealSection.BREAKFAST) && breakfastCategories.isNotEmpty()) {
                        item(key = "header_breakfast") {
                            MainSectionHeader(
                                title = "১. সকালের খাবার",
                                activeCount = bActive,
                                totalCount = bTotal
                            )
                        }
                        items(breakfastCategories, key = { "b_${it.id}" }) { cat ->
                            val catItems = filteredFoodsByCategory[cat.id].orEmpty()
                            if (searchQuery.isNotBlank() && catItems.isEmpty()) return@items
                            val allInCat = foods.filter { it.categoryId == cat.id }
                            val isExpanded = searchQuery.isNotBlank() ||
                                selectedSection == MainMealSection.BREAKFAST ||
                                cat.id in expandedCategoryIds
                            CategoryChecklistCard(
                                cat = cat,
                                allItemsInCat = allInCat,
                                visibleItems = catItems,
                                isExpanded = isExpanded,
                                recipesByFoodId = recipesByFoodId,
                                onToggleExpand = {
                                    expandedCategoryIds = if (cat.id in expandedCategoryIds) {
                                        expandedCategoryIds - cat.id
                                    } else {
                                        expandedCategoryIds + cat.id
                                    }
                                },
                                onEditCategory = { categoryToEdit = cat },
                                onToggleFoodActive = onToggleFoodActive,
                                onBatchSetActive = { target ->
                                    allInCat.filter { it.isActive != target }.forEach { onToggleFoodActive(it) }
                                },
                                onEditFood = { foodToEdit = it },
                                onEditRecipe = { foodForRecipeEdit = it }
                            )
                        }
                    }

                    // ২. দুপুরের খাবার
                    if ((selectedSection == MainMealSection.ALL || selectedSection == MainMealSection.LUNCH) && lunchCategories.isNotEmpty()) {
                        item(key = "header_lunch") {
                            MainSectionHeader(
                                title = "২. দুপুরের খাবার",
                                activeCount = lActive,
                                totalCount = lTotal
                            )
                        }
                        items(lunchCategories, key = { "l_${it.id}" }) { cat ->
                            val catItems = filteredFoodsByCategory[cat.id].orEmpty()
                            if (searchQuery.isNotBlank() && catItems.isEmpty()) return@items
                            val allInCat = foods.filter { it.categoryId == cat.id }
                            val isExpanded = searchQuery.isNotBlank() || cat.id in expandedCategoryIds
                            CategoryChecklistCard(
                                cat = cat,
                                allItemsInCat = allInCat,
                                visibleItems = catItems,
                                isExpanded = isExpanded,
                                recipesByFoodId = recipesByFoodId,
                                onToggleExpand = {
                                    expandedCategoryIds = if (cat.id in expandedCategoryIds) {
                                        expandedCategoryIds - cat.id
                                    } else {
                                        expandedCategoryIds + cat.id
                                    }
                                },
                                onEditCategory = { categoryToEdit = cat },
                                onToggleFoodActive = onToggleFoodActive,
                                onBatchSetActive = { target ->
                                    allInCat.filter { it.isActive != target }.forEach { onToggleFoodActive(it) }
                                },
                                onEditFood = { foodToEdit = it },
                                onEditRecipe = { foodForRecipeEdit = it }
                            )
                        }
                    }
                }

                FoodManagementSubTab.MAPPING -> {
                    item(key = "mapping_search") {
                        AppCard(modifier = Modifier.fillMaxWidth()) {
                            AppTextField(
                                value = mappingSearchQuery,
                                onValueChange = { mappingSearchQuery = it },
                                placeholder = "তরকারি খুঁজুন (যেমন: ফুলকপি, লাউ, বেগুন, C01)...",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mapping_search_input")
                            )
                        }
                    }
                    if (filteredCurryItems.isNotEmpty() && fishItems.isNotEmpty()) {
                        item(key = "curry_fish_mapping_section") {
                            CurryFishMappingSection(
                                curries = filteredCurryItems,
                                fishes = fishItems,
                                curryFishMappings = curryFishMappings,
                                expandedCurryIds = expandedMappingCurryIds,
                                onToggleExpand = { cId ->
                                    expandedMappingCurryIds = if (cId in expandedMappingCurryIds) {
                                        expandedMappingCurryIds - cId
                                    } else {
                                        expandedMappingCurryIds + cId
                                    }
                                },
                                onUpdateMapping = onUpdateCurryFishMapping
                            )
                        }
                    } else {
                        item(key = "mapping_empty") {
                            AppCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "ম্যাপিং করার মতো কোনো তরকারি বা মাছ পাওয়া যায়নি।",
                                    color = BazarTheme.colors.mu,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                FoodManagementSubTab.INGREDIENTS -> {
                    item(key = "ingredient_management_section") {
                        IngredientManagementSection(
                            ingredients = ingredients,
                            recipeIngredients = recipeIngredients,
                            bazarCategories = bazarCategories,
                            bazarItems = bazarItems,
                            onAddIngredient = onAddMasterIngredient,
                            onUpdateIngredient = onUpdateMasterIngredient,
                            onDeleteIngredient = onDeleteMasterIngredient
                        )
                    }
                }
            }
        }
    }

    if (showNewCategorySheet) {
        CategoryEditorSheet(
            existingCategory = null,
            itemCountInCategory = 0,
            onDismiss = { showNewCategorySheet = false },
            onSave = { name, desc, slot ->
                onAddCategory(name, desc, slot)
                showNewCategorySheet = false
            }
        )
    }

    categoryToEdit?.let { cat ->
        val totalInCat = foods.count { it.categoryId == cat.id }
        CategoryEditorSheet(
            existingCategory = cat,
            itemCountInCategory = totalInCat,
            onDismiss = { categoryToEdit = null },
            onSave = { name, desc, _ ->
                onRenameCategory(cat, name, desc)
                categoryToEdit = null
            },
            onDelete = {
                onDeleteCategory(cat)
                categoryToEdit = null
            }
        )
    }

    if (showNewFoodSheet) {
        FoodItemEditorSheet(
            existingItem = null,
            categories = categories,
            initialCategoryId = preselectedCategoryId,
            onDismiss = { showNewFoodSheet = false },
            onSave = { created ->
                onAddFood(created)
                showNewFoodSheet = false
            }
        )
    }

    foodToEdit?.let { item ->
        FoodItemEditorSheet(
            existingItem = item,
            categories = categories,
            initialCategoryId = item.categoryId,
            onDismiss = { foodToEdit = null },
            onSave = { updated ->
                onUpdateFood(updated)
                foodToEdit = null
            },
            onDelete = { toDelete ->
                onDeleteFood(toDelete)
                foodToEdit = null
            }
        )
    }

    foodForRecipeEdit?.let { food ->
        val latestRecipe = recipeIngredients.filter { it.foodItemId == food.id }
        val bazarCategoryNames = remember(bazarCategories) {
            bazarCategories.sortedBy { it.sortOrder }.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct()
        }
        RecipeIngredientEditorSheet(
            foodItem = food,
            recipeIngredients = latestRecipe,
            availableIngredients = ingredients,
            bazarCategoryNames = bazarCategoryNames,
            bazarCategories = bazarCategories,
            bazarItems = bazarItems,
            onDismiss = { foodForRecipeEdit = null },
            onAddIngredient = { name, cat, qty, unit ->
                onAddIngredientToFood(food.id, name, cat, qty, unit)
            },
            onUpdateIngredient = { relId, ingId, qty, unit ->
                onUpdateIngredient(relId, food.id, ingId, qty, unit)
            },
            onDeleteIngredient = { relId ->
                onDeleteIngredient(relId)
            }
        )
    }
}
