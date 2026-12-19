package com.asur.gymapp.diet

import com.asur.gymapp.core.FoodDetail
import com.asur.gymapp.ui.AppColors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun FoodSearchScreen(
    onFoodSelected: (NewDietEntry) -> Unit,
    onBack: () -> Unit,
    // An initializer is required in common code; see NotificationsScreen.
    viewModel: FoodSearchViewModel = viewModel { FoodSearchViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query = state.query
    val results = state.results.orEmpty()

    val exit = {
        viewModel.onExit()
        onBack()
    }

    val food = state.selectedFood
    if (food != null) {
        PortionPickerScreen(
            food = food,
            onConfirm = { entry ->
                viewModel.onExit()
                onFoodSelected(entry)
            },
            onBack = viewModel::onPortionPickerBack
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                modifier = Modifier.size(22.dp).clickable(onClick = exit)
            )
            Spacer(Modifier.width(14.dp))
            Text("Search food", style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), fontWeight = FontWeight.Medium)
        }

        Row(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = AppColors.TextTertiary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Search USDA food database", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextTertiary)
                }
                BasicTextField(
                    value = query,
                    onValueChange = viewModel::onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.onSearchAction() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Clear",
                    tint = AppColors.TextTertiary,
                    modifier = Modifier.size(15.dp).clickable(onClick = viewModel::onClearQuery)
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(16.dp))
        }

        if (state.searching || state.loadingFood) {
            Box(modifier = Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else if (state.results == null) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = AppColors.TextTertiary, modifier = Modifier.size(26.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    "Search a food and press enter or the search key.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (results.isEmpty()) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.SearchOff, contentDescription = null, tint = AppColors.TextTertiary, modifier = Modifier.size(26.dp))
                Spacer(Modifier.height(12.dp))
                Text("No results for \"${state.resultsQuery}\"", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(results, key = { _, r -> r.fdcId }) { index, result ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable { viewModel.onResultClicked(result.fdcId) }
                            .padding(vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(result.description, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            val cal = result.caloriesPer100g?.toInt()
                            val prot = result.proteinPer100g
                            val details = buildString {
                                if (cal != null) append("$cal cal/100g")
                                if (prot != null) append(" · ${prot.toInt()}g protein")
                                result.brandOwner?.let { append(" · $it") }
                            }
                            if (details.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(details, style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary)
                            }
                        }
                    }
                    if (index < results.lastIndex) HorizontalDivider(color = AppColors.Divider)
                }
            }
        }
    }
}
@Composable
private fun PortionPickerScreen(
    food: FoodDetail,
    onConfirm: (NewDietEntry) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                modifier = Modifier.size(22.dp).clickable(onClick = onBack)
            )
            Spacer(Modifier.width(14.dp))
            Text(
                food.description,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                modifier = Modifier.weight(1f)
            )
        }

        if (food.portions.isEmpty()) {
            GramsEntryPicker(food = food, onConfirm = onConfirm)
        } else {
            PortionListPicker(food = food, onConfirm = onConfirm)
        }
    }
}

@Composable
private fun ColumnScope.PortionListPicker(
    food: FoodDetail,
    onConfirm: (NewDietEntry) -> Unit
) {
    // Saveable and keyed to the food, so rotating keeps the choice.
    var selectedIndex by rememberSaveable(food.fdcId) { mutableStateOf(0) }
    var quantityText by rememberSaveable(food.fdcId) { mutableStateOf("1") }
    val selectedPortion = food.portions.getOrNull(selectedIndex)
    val quantity = parsePositiveAmount(quantityText)

    Text("PORTION", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))

    LazyColumn(modifier = Modifier.weight(1f)) {
        itemsIndexed(food.portions) { index, portion ->
            val selected = index == selectedIndex
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) AppColors.AccentContainer else MaterialTheme.colorScheme.surface)
                    .clickable { selectedIndex = index }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(portion.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("${portion.grams.toInt()}g", style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary)
                }
                if (selected) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Quantity", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        BasicTextField(
            value = quantityText,
            onValueChange = { raw -> quantityText = sanitizeAmount(raw, maxLength = 5) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.End),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.width(60.dp)
        )
    }
    if (quantity == null) {
        Spacer(Modifier.height(6.dp))
        Text("Enter a quantity greater than 0", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }

    Spacer(Modifier.height(16.dp))
    val valid = selectedPortion != null && quantity != null
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (valid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = valid) {
                val portion = selectedPortion ?: return@clickable
                val qty = quantity ?: return@clickable
                onConfirm(portionDietEntry(food, portion, qty))
            }
            .padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            "Add to log",
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            fontWeight = FontWeight.Medium,
            color = if (valid) AppColors.OnAccent else AppColors.TextTertiary
        )
    }
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun ColumnScope.GramsEntryPicker(
    food: FoodDetail,
    onConfirm: (NewDietEntry) -> Unit
) {
    var gramsText by rememberSaveable(food.fdcId) { mutableStateOf("100") }
    val grams = parsePositiveAmount(gramsText)

    Text(
        "No preset portions for this food — enter the weight directly.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 20.dp)
    )

    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 18.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = gramsText,
            onValueChange = { raw -> gramsText = sanitizeAmount(raw, maxLength = 6) },
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 28.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).padding(vertical = 14.dp)
        )
        Text("g", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextTertiary)
    }

    if (grams == null) {
        Spacer(Modifier.height(6.dp))
        Text("Enter a weight greater than 0", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }

    Spacer(Modifier.weight(1f))

    val valid = grams != null
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (valid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = valid) {
                val g = grams ?: return@clickable
                onConfirm(gramsDietEntry(food, g))
            }
            .padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            "Add to log",
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            fontWeight = FontWeight.Medium,
            color = if (valid) AppColors.OnAccent else AppColors.TextTertiary
        )
    }
    Spacer(Modifier.height(24.dp))
}
