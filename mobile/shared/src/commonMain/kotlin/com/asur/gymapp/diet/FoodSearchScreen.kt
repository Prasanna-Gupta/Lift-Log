package com.asur.gymapp.diet

import com.asur.gymapp.core.FoodDetail
import com.asur.gymapp.core.FoodPortion
import com.asur.gymapp.core.FoodSearchResult
import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.ui.LoadingState
import com.asur.gymapp.ui.MessageState
import com.asur.gymapp.ui.PrimaryButton
import com.asur.gymapp.ui.Radius
import com.asur.gymapp.ui.Spacing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt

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

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = "Log food", onBack = exit)

        // Search field: accent outline while there's text in it.
        val fieldShape = RoundedCornerShape(Radius.control)
        Row(
            modifier = Modifier.padding(horizontal = Spacing.screen).fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(fieldShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, if (query.isNotEmpty()) MaterialTheme.colorScheme.primary else AppColors.Divider, fieldShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Search foods, e.g. chicken breast", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextTertiary)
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
                IconButton(onClick = viewModel::onClearQuery, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
            }
        }

        state.error?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = Spacing.md)
            )
        }

        when {
            state.searching || state.loadingFood -> LoadingState()
            state.results == null -> MessageState(
                title = "Find a food",
                body = "Search the USDA database. Results show calories per 100 g.",
                icon = Icons.Filled.Search,
                modifier = Modifier.padding(top = Spacing.xxl)
            )
            results.isEmpty() -> MessageState(
                title = "No results for \"${state.resultsQuery}\"",
                body = "Try a simpler name, like \"rice\" or \"egg\".",
                icon = Icons.Filled.SearchOff,
                modifier = Modifier.padding(top = Spacing.xxl)
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, top = Spacing.lg, bottom = Spacing.xxl)
            ) {
                item(key = "count", contentType = "label") {
                    Text(
                        "${results.size} RESULTS · PER 100 G",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(start = 2.dp, bottom = Spacing.sm)
                    )
                }
                itemsIndexed(results, key = { _, r -> r.fdcId }, contentType = { _, _ -> "result" }) { index, result ->
                    val top = if (index == 0) Radius.card else 0.dp
                    val bottom = if (index == results.lastIndex) Radius.card else 0.dp
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        FoodResultRow(result, onClick = { viewModel.onResultClicked(result.fdcId) })
                        if (index < results.lastIndex) HorizontalDivider(color = AppColors.Divider)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenHeader(title: String, onBack: () -> Unit, subtitle: String? = null) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm, bottom = Spacing.md)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = Spacing.xs, end = Spacing.screen),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(22.dp))
            }
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 52.dp, end = Spacing.screen))
        }
    }
}

@Composable
private fun FoodResultRow(result: FoodSearchResult, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(result.description, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val details = remember(result) {
                listOfNotNull(
                    result.proteinPer100g?.let { "${it.roundToInt()}g protein" },
                    result.fatPer100g?.let { "${it.roundToInt()}g fat" },
                    result.brandOwner,
                ).joinToString(" · ")
            }
            if (details.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                Text(details, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(Spacing.md))
        Column(horizontalAlignment = Alignment.End) {
            Text(result.caloriesPer100g?.roundToInt()?.toString() ?: "—", style = MaterialTheme.typography.titleSmall)
            Text("kcal", style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary)
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = AppColors.TextTertiary,
            modifier = Modifier.padding(start = Spacing.xs).size(20.dp)
        )
    }
}

@Composable
private fun PortionPickerScreen(
    food: FoodDetail,
    onConfirm: (NewDietEntry) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        ScreenHeader(
            title = food.description,
            onBack = onBack,
            subtitle = food.caloriesPer100g?.let { "USDA · per 100 g: ${it.roundToInt()} kcal" }
        )
        if (food.portions.isEmpty()) {
            GramsEntryPicker(food = food, onConfirm = onConfirm)
        } else {
            PortionListPicker(food = food, onConfirm = onConfirm)
        }
    }
}

/** Live calories and macros for what's about to be logged. */
@Composable
private fun EntryPreviewCard(entry: NewDietEntry?, totalGrams: Double?) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier.padding(horizontal = Spacing.screen).fillMaxWidth()
            .clip(shape)
            .background(AppColors.AccentContainerDim)
            .border(1.dp, AppColors.AccentContainer, shape)
            .padding(Spacing.lg)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                buildAnnotatedString {
                    append(entry?.calories?.toString() ?: "—")
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = MaterialTheme.typography.bodyMedium.fontSize)) {
                        append(" kcal")
                    }
                },
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.weight(1f)
            )
            totalGrams?.let {
                Text("${formatAmount(it.roundToOneDecimal())} g total", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp))
            }
        }
        Spacer(Modifier.height(Spacing.md))
        HorizontalDivider(color = AppColors.AccentContainer)
        Spacer(Modifier.height(Spacing.md))
        Row {
            PreviewStat("Protein", entry?.proteinG, Modifier.weight(1f))
            PreviewStat("Fat", entry?.fatG, Modifier.weight(1f))
            PreviewStat("Fiber", entry?.fiberG, Modifier.weight(1f))
        }
    }
}

private fun Double.roundToOneDecimal(): Double = (this * 10).roundToInt() / 10.0

@Composable
private fun PreviewStat(label: String, grams: Double?, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(grams?.let { "${it.roundToInt()}g" } ?: "—", style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    val entry = if (selectedPortion != null && quantity != null) portionDietEntry(food, selectedPortion, quantity) else null

    EntryPreviewCard(entry = entry, totalGrams = if (selectedPortion != null && quantity != null) selectedPortion.grams * quantity else null)

    LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, top = Spacing.xl, bottom = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        item(key = "portion-label", contentType = "label") {
            Text("PORTION", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 2.dp))
        }
        itemsIndexed(food.portions, contentType = { _, _ -> "portion" }) { index, portion ->
            PortionRow(portion = portion, selected = index == selectedIndex, onClick = { selectedIndex = index })
        }
        item(key = "quantity", contentType = "quantity") {
            Column(modifier = Modifier.padding(top = Spacing.md)) {
                Text("QUANTITY", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 2.dp, bottom = Spacing.sm))
                QuantityStepper(
                    text = quantityText,
                    onTextChange = { raw -> quantityText = sanitizeAmount(raw, maxLength = 5) },
                    onStep = { up -> quantityText = formatAmount(stepQuantity(quantity, up)) }
                )
                if (quantity == null) {
                    Spacer(Modifier.height(6.dp))
                    Text("Enter a quantity greater than 0", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    AddToLogBar(entry = entry, onConfirm = onConfirm)
}

@Composable
private fun PortionRow(portion: FoodPortion, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(Radius.control)
    Row(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else AppColors.Divider, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected) {
            Box(
                modifier = Modifier.size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = AppColors.OnAccent, modifier = Modifier.size(13.dp))
            }
        } else {
            Box(modifier = Modifier.size(20.dp).border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape))
        }
        Spacer(Modifier.width(Spacing.md))
        Text(portion.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(Spacing.sm))
        Text("${formatAmount(portion.grams.roundToOneDecimal())} g", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun QuantityStepper(text: String, onTextChange: (String) -> Unit, onStep: (up: Boolean) -> Unit) {
    val shape = RoundedCornerShape(Radius.card)
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, shape)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepButton(icon = Icons.Filled.Remove, label = "Less", onClick = { onStep(false) })
        BasicTextField(
            value = text,
            onValueChange = onTextChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f)
        )
        StepButton(icon = Icons.Filled.Add, label = "More", onClick = { onStep(true) })
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.AccentContainer)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = AppColors.OnAccentContainer, modifier = Modifier.size(20.dp))
    }
}

/** The pinned bottom bar: "Add to log · 241 kcal". */
@Composable
private fun AddToLogBar(entry: NewDietEntry?, onConfirm: (NewDietEntry) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        HorizontalDivider(color = AppColors.Divider)
        PrimaryButton(
            text = if (entry != null) "Add to log · ${entry.calories} kcal" else "Add to log",
            onClick = { entry?.let(onConfirm) },
            enabled = entry != null,
            modifier = Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = Spacing.md, bottom = Spacing.xxl)
        )
    }
}

private val quickGrams = listOf(25, 50, 100, 150, 200)

@Composable
private fun ColumnScope.GramsEntryPicker(
    food: FoodDetail,
    onConfirm: (NewDietEntry) -> Unit
) {
    var gramsText by rememberSaveable(food.fdcId) { mutableStateOf("100") }
    val grams = parsePositiveAmount(gramsText)
    val entry = grams?.let { gramsDietEntry(food, it) }

    EntryPreviewCard(entry = entry, totalGrams = grams)

    Column(
        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = Spacing.screen)
    ) {
        Spacer(Modifier.height(Spacing.xl))
        Text("WEIGHT", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 2.dp, bottom = Spacing.sm))
        val fieldShape = RoundedCornerShape(Radius.card)
        Row(
            modifier = Modifier.fillMaxWidth()
                .heightIn(min = 72.dp)
                .clip(fieldShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.primary, fieldShape)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = gramsText,
                onValueChange = { raw -> gramsText = sanitizeAmount(raw, maxLength = 6) },
                singleLine = true,
                textStyle = MaterialTheme.typography.displaySmall.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            Text("g", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            quickGrams.forEach { g ->
                val selected = grams == g.toDouble()
                val chipShape = RoundedCornerShape(18.dp)
                Box(
                    modifier = Modifier.weight(1f)
                        .height(36.dp)
                        .clip(chipShape)
                        .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface)
                        .border(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else AppColors.Divider, chipShape)
                        .clickable { gramsText = g.toString() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "$g g",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (grams == null) {
            Text("Enter a weight greater than 0", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        } else {
            Text("This food has no preset portions, so enter the weight.", style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary)
        }
    }

    AddToLogBar(entry = entry, onConfirm = onConfirm)
}
