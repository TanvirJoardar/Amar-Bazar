package com.example.meal.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meal.data.model.CategoryType
import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.MealPlanDayEntity
import com.example.meal.data.model.MealSlot
import com.example.meal.domain.MealJsonCodec
import com.example.ui.components.AppBottomSheet
import com.example.ui.components.AppDropdown
import com.example.ui.theme.BazarTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MealDayEditSheet(
    day: MealPlanDayEntity,
    categories: List<FoodCategoryEntity>,
    foods: List<FoodItemEntity>,
    onDismiss: () -> Unit,
    onSave: (MealPlanDayEntity) -> Unit
) {
    val activeFoods = remember(foods) { foods.filter { it.isActive } }
    val catById = remember(categories) { categories.associateBy { it.id } }

    var mealType by remember(day) { mutableStateOf(day.mealType) }

    val breakfastCandidates = remember(activeFoods, catById) {
        activeFoods.filter {
            val slot = catById[it.categoryId]?.mealSlot
            slot == MealSlot.BREAKFAST || slot == MealSlot.ANY
        }
    }
    val lunchVegCandidates = remember(activeFoods, catById) {
        activeFoods.filter {
            val type = catById[it.categoryId]?.categoryType
            type == CategoryType.LUNCH_VEGETABLE || (it.isVegetarian && !it.isBhorta && !it.isDal && catById[it.categoryId]?.mealSlot != MealSlot.BREAKFAST)
        }
    }
    val lunchCurryBaseCandidates = remember(activeFoods, catById) {
        activeFoods.filter {
            val type = catById[it.categoryId]?.categoryType
            (type == CategoryType.LUNCH_CURRY || type == CategoryType.CUSTOM) &&
                !it.isBhorta && !it.containsFish && !it.containsMeat && !it.containsEgg
        }
    }
    val lunchProteinCandidates = remember(activeFoods, catById) {
        activeFoods.filter {
            val type = catById[it.categoryId]?.categoryType
            (type == CategoryType.LUNCH_PROTEIN || it.containsFish || it.containsMeat || it.containsEgg) &&
                catById[it.categoryId]?.mealSlot != MealSlot.BREAKFAST &&
                !it.isBhorta &&
                !it.isSkinFry
        }
    }
    val bhortaCandidates = remember(activeFoods) {
        activeFoods.filter { it.isBhorta }
    }
    val saladAndExtraCandidates = remember(activeFoods, catById) {
        activeFoods.filter {
            catById[it.categoryId]?.categoryType == CategoryType.LUNCH_EXTRA || it.foodType == "SALAD" || it.foodType == "EXTRA"
        }
    }
    val dinnerCandidates = remember(activeFoods, catById) {
        activeFoods.filter {
            val slot = catById[it.categoryId]?.mealSlot
            (slot == MealSlot.LUNCH || slot == MealSlot.ANY) &&
                it.isVegetarian &&
                !it.containsFish &&
                !it.containsMeat &&
                !it.containsEgg &&
                !it.isSkinFry &&
                !it.isBhorta &&
                !it.isDal &&
                it.foodType != "SALAD" &&
                it.foodType != "EXTRA"
        }
    }

    val foodMap = remember(foods) { foods.associateBy { it.id } }

    var selectedBreakfastId by remember(day) {
        mutableStateOf(MealJsonCodec.decodeIdList(day.breakfastItemIdsJson).firstOrNull() ?: breakfastCandidates.firstOrNull()?.id)
    }
    var selectedLunchVegId by remember(day) {
        mutableStateOf(MealJsonCodec.decodeIdList(day.lunchVegetableIdsJson).firstOrNull() ?: lunchVegCandidates.firstOrNull()?.id)
    }
    var selectedLunchCurryBaseId by remember(day) {
        val existingCurryIds = MealJsonCodec.decodeIdList(day.lunchCurryIdsJson)
        mutableStateOf(existingCurryIds.firstOrNull { id ->
            val f = foodMap[id]
            f != null && !f.containsFish && !f.containsMeat && !f.containsEgg
        })
    }
    var selectedLunchProteinId by remember(day) {
        val existingCurryIds = MealJsonCodec.decodeIdList(day.lunchCurryIdsJson)
        mutableStateOf(
            existingCurryIds.firstOrNull { id ->
                val f = foodMap[id]
                f != null && (f.containsFish || f.containsMeat || f.containsEgg)
            } ?: lunchProteinCandidates.firstOrNull()?.id
        )
    }
    var selectedBhortaIds by remember(day) {
        mutableStateOf(MealJsonCodec.decodeIdList(day.lunchBhortaIdsJson))
    }
    var lunchDalIncluded by remember(day) { mutableStateOf(day.lunchDalIncluded) }
    var selectedLunchExtraIds by remember(day) {
        mutableStateOf(MealJsonCodec.decodeIdList(day.lunchSaladIdsJson) + MealJsonCodec.decodeIdList(day.lunchExtraIdsJson))
    }
    var selectedDinnerIds by remember(day) {
        mutableStateOf(MealJsonCodec.decodeIdList(day.dinnerItemIdsJson))
    }

    var lockBreakfast by remember(day) { mutableStateOf(day.breakfastLocked) }
    var lockLunch by remember(day) { mutableStateOf(day.lunchLocked) }
    var lockDinner by remember(day) { mutableStateOf(day.dinnerLocked) }

    AppBottomSheet(
        title = "${day.dayName} (${day.date})",
        onDismissRequest = onDismiss,
        onSave = {
            val isBhorta = mealType == "bhorta_day"
            val updated = day.copy(
                mealType = mealType,
                breakfastBaseItem = "",
                breakfastItemIdsJson = MealJsonCodec.encodeIdList(listOfNotNull(selectedBreakfastId)),
                breakfastLocked = lockBreakfast,
                lunchBaseItem = "",
                lunchVegetableIdsJson = if (isBhorta) "[]" else MealJsonCodec.encodeIdList(listOfNotNull(selectedLunchVegId)),
                lunchCurryIdsJson = if (isBhorta) {
                    "[]"
                } else {
                    MealJsonCodec.encodeIdList(listOfNotNull(selectedLunchCurryBaseId, selectedLunchProteinId).distinct())
                },
                lunchBhortaIdsJson = if (isBhorta) MealJsonCodec.encodeIdList(selectedBhortaIds) else "[]",
                lunchDalIncluded = if (isBhorta) true else lunchDalIncluded,
                lunchSaladIdsJson = MealJsonCodec.encodeIdList(
                    selectedLunchExtraIds.filter { id -> foods.find { it.id == id }?.foodType == "SALAD" }
                ),
                lunchExtraIdsJson = MealJsonCodec.encodeIdList(
                    selectedLunchExtraIds.filter { id -> foods.find { it.id == id }?.foodType != "SALAD" }
                ),
                lunchLocked = lockLunch,
                dinnerBaseItem = "",
                dinnerItemIdsJson = if (isBhorta) MealJsonCodec.encodeIdList(selectedDinnerIds.take(1)) else "[]",
                dinnerLocked = lockDinner
            )
            onSave(updated)
        }
    ) {
        // Day type switch
        Text("দিনের ধরন", color = BazarTheme.colors.mu, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mealType != "bhorta_day",
                onClick = {
                    mealType = "normal"
                    selectedDinnerIds = emptyList()
                },
                label = { Text("সাধারণ দিন") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BazarTheme.colors.pr2,
                    selectedLabelColor = BazarTheme.colors.pr
                )
            )
            FilterChip(
                selected = mealType == "bhorta_day",
                onClick = {
                    mealType = "bhorta_day"
                    lunchDalIncluded = true
                    if (selectedDinnerIds.isEmpty()) {
                        dinnerCandidates.firstOrNull()?.let { selectedDinnerIds = listOf(it.id) }
                    } else if (selectedDinnerIds.size > 1) {
                        selectedDinnerIds = selectedDinnerIds.take(1)
                    }
                },
                label = { Text("ভর্তা দিবস (Bhorta Day)") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BazarTheme.colors.pr2,
                    selectedLabelColor = BazarTheme.colors.pr
                )
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = BazarTheme.colors.bd)

        // Breakfast
        val bName = breakfastCandidates.find { it.id == selectedBreakfastId }?.name ?: "বাছাই করুন"
        AppDropdown(
            items = breakfastCandidates.map { it.name },
            selectedItem = bName,
            onItemSelected = { chosen ->
                selectedBreakfastId = breakfastCandidates.find { it.name == chosen }?.id
            },
            label = "সকালের খাবার",
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = lockBreakfast, onCheckedChange = { lockBreakfast = it })
            Text("সকাল লক রাখুন (রিজেনারেটে বদলাবে না)", fontSize = 12.sp, color = BazarTheme.colors.mu)
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = BazarTheme.colors.bd)

        // Lunch
        if (mealType == "bhorta_day") {
            Text(
                text = "ভর্তা বাছাই করুন (কমপক্ষে ২টি) + ডাল আবশ্যক",
                color = BazarTheme.colors.tx,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                bhortaCandidates.forEach { b ->
                    val chosen = b.id in selectedBhortaIds
                    FilterChip(
                        selected = chosen,
                        onClick = {
                            selectedBhortaIds = if (chosen) selectedBhortaIds - b.id else selectedBhortaIds + b.id
                        },
                        label = { Text(b.name, fontSize = 12.sp) }
                    )
                }
            }
        } else {
            val vName = lunchVegCandidates.find { it.id == selectedLunchVegId }?.name ?: "বাছাই করুন"
            AppDropdown(
                items = lunchVegCandidates.map { it.name },
                selectedItem = vName,
                onItemSelected = { chosen ->
                    selectedLunchVegId = lunchVegCandidates.find { it.name == chosen }?.id
                },
                label = "দুপুরের সবজি / ভাজি",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            val noCurryLabel = "নেই (সরাসরি মাছ/মাংস/ডিম)"
            val curryBaseName = lunchCurryBaseCandidates.find { it.id == selectedLunchCurryBaseId }?.name ?: noCurryLabel
            AppDropdown(
                items = listOf(noCurryLabel) + lunchCurryBaseCandidates.map { it.name },
                selectedItem = curryBaseName,
                onItemSelected = { chosen ->
                    selectedLunchCurryBaseId = if (chosen == noCurryLabel) {
                        null
                    } else {
                        lunchCurryBaseCandidates.find { it.name == chosen }?.id
                    }
                },
                label = "দুপুরের তরকারি (মাছ/ডিমের সাথে ঐচ্ছিক)",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            val pName = lunchProteinCandidates.find { it.id == selectedLunchProteinId }?.name ?: "বাছাই করুন"
            AppDropdown(
                items = lunchProteinCandidates.map { it.name },
                selectedItem = pName,
                onItemSelected = { chosen ->
                    selectedLunchProteinId = lunchProteinCandidates.find { it.name == chosen }?.id
                },
                label = "দুপুরের মাছ / মাংস / ডিম (আবশ্যক)",
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = lunchDalIncluded, onCheckedChange = { lunchDalIncluded = it })
                Text("দুপুরে ডাল রাখুন", fontSize = 13.sp, color = BazarTheme.colors.tx)
            }
        }

        if (saladAndExtraCandidates.isNotEmpty()) {
            Text("সালাদ ও অতিরিক্ত", color = BazarTheme.colors.mu, fontSize = 12.sp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                saladAndExtraCandidates.forEach { ex ->
                    val chosen = ex.id in selectedLunchExtraIds
                    FilterChip(
                        selected = chosen,
                        onClick = {
                            selectedLunchExtraIds = if (chosen) selectedLunchExtraIds - ex.id else selectedLunchExtraIds + ex.id
                        },
                        label = { Text(ex.name, fontSize = 11.sp) }
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = lockLunch, onCheckedChange = { lockLunch = it })
            Text("দুপুর লক রাখুন", fontSize = 12.sp, color = BazarTheme.colors.mu)
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = BazarTheme.colors.bd)

        // Dinner
        if (mealType == "bhorta_day") {
            Text(
                text = "রাতের খাবার (ভর্তা দিবসে ঠিক ১টি নিরামিষ তরকারি বাধ্যতামূলক)",
                color = BazarTheme.colors.tx,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                dinnerCandidates.take(24).forEach { d ->
                    val chosen = d.id in selectedDinnerIds
                    FilterChip(
                        selected = chosen,
                        onClick = {
                            selectedDinnerIds = if (chosen) emptyList() else listOf(d.id)
                        },
                        label = { Text(d.name, fontSize = 12.sp) }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = lockDinner, onCheckedChange = { lockDinner = it })
                Text("রাত লক রাখুন", fontSize = 12.sp, color = BazarTheme.colors.mu)
            }
        } else {
            Text(
                text = "রাতের খাবার: সাধারণ দিনে রাতের খাবার থাকবে না",
                color = BazarTheme.colors.mu,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp
            )
        }
    }
}
