package com.moamen.pos.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.components.ResponsiveDialog
import com.moamen.pos.ui.icons.ArrowDropDown
import com.moamen.pos.ui.icons.Check
import com.moamen.pos.ui.icons.Clear
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.theme.MyApplicationTheme
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.UiSpacing
import com.moamen.pos.util.AppLog

/**
 * Reusable Searchable Dropdown Component.
 * Opens a clean, crash-proof Search Dialog upon selection with instant filter and scrollable list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SearchableDropdown(
    label: String,
    options: List<T>,
    selectedOption: T?,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    optionToString: (T) -> String = { it?.toString() ?: "Not Available" },
    placeholder: String = "اختر من القائمة...",
    searchPlaceholder: String = "بحث...",
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
    itemSecondaryText: ((T) -> String)? = null,
    customItemContent: (@Composable (T, Boolean) -> Unit)? = null,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = selectedOption?.let { optionToString(it) }.orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            leadingIcon = leadingIcon,
            trailingIcon = {
                Icon(
                    Icons.Default.ArrowDropDown,
                    contentDescription = stringResource(R.string.components_searchable_dropdown_3),
                    tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else Color.Gray,
                )
            },
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PosPrimary,
                    focusedLabelColor = PosPrimary,
                ),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        )

        if (enabled) {
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .clickable { showDialog = true },
            )
        }
    }

    if (showDialog && enabled) {
        SearchableSelectionDialog(
            title = label,
            options = options,
            selectedOption = selectedOption,
            onOptionSelected = { option ->
                onOptionSelected(option)
                showDialog = false
            },
            onDismiss = { showDialog = false },
            optionToString = optionToString,
            searchPlaceholder = searchPlaceholder,
            itemSecondaryText = itemSecondaryText,
            customItemContent = customItemContent,
        )
    }
}

/**
 * Clean, fail-safe Search Selection Dialog.
 */
@Composable
fun <T> SearchableSelectionDialog(
    title: String,
    options: List<T>,
    selectedOption: T?,
    onOptionSelected: (T) -> Unit,
    onDismiss: () -> Unit,
    optionToString: (T) -> String,
    searchPlaceholder: String,
    itemSecondaryText: ((T) -> String)?,
    customItemContent: (@Composable (T, Boolean) -> Unit)?,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    val filteredOptions =
        remember(options, searchQuery) {
            if (searchQuery.isBlank()) {
                options
            } else {
                options.filter { option ->
                    val primaryLabel = optionToString(option)
                    val secondaryLabel = itemSecondaryText?.invoke(option).orEmpty()
                    primaryLabel.contains(searchQuery, ignoreCase = true) ||
                        secondaryLabel.contains(searchQuery, ignoreCase = true)
                }
            }
        }

    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (e: IllegalStateException) {
            AppLog.w("SearchableDropdown", "Search field focus request failed: ${e.javaClass.simpleName}")
        }
    }

    ResponsiveDialog(onDismissRequest = onDismiss) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .padding(4.dp),
            ) {
                Column(
                    modifier = Modifier.padding(UiSpacing.medium),
                ) {
                    // Title Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = PosPrimary,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.common_close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(UiSpacing.small))

                    // Search Input
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(searchPlaceholder, fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = stringResource(R.string.common_search),
                                tint = PosPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        Icons.Default.Clear,
                                        contentDescription = stringResource(R.string.common_clear),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PosPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            ),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                    )

                    Spacer(modifier = Modifier.height(UiSpacing.mediumSmall))

                    if (filteredOptions.isEmpty()) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.components_searchable_dropdown_4),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(filteredOptions) { option ->
                                val isSelected = option == selectedOption

                                Surface(
                                    onClick = { onOptionSelected(option) },
                                    shape = MaterialTheme.shapes.small,
                                    color = if (isSelected) PosPrimary.copy(alpha = 0.12f) else Color.Transparent,
                                    border = if (isSelected) BorderStroke(1.dp, PosPrimary) else null,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (customItemContent != null) {
                                            customItemContent(option, isSelected)
                                        } else {
                                            val primaryText = optionToString(option)
                                            val secondaryText = itemSecondaryText?.invoke(option)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = primaryText,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    fontSize = 14.sp,
                                                    color = if (isSelected) PosPrimary else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (!secondaryText.isNullOrBlank()) {
                                                    Text(
                                                        text = secondaryText,
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            if (isSelected) {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = stringResource(R.string.components_searchable_dropdown_1),
                                                    tint = PosPrimary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Convenience Searchable Dropdown for simple String lists.
 */
@Composable
fun SearchableStringDropdown(
    label: String,
    options: List<String>,
    selectedOption: String,
    onOptionSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "اختر...",
    searchPlaceholder: String = "بحث...",
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
) {
    SearchableDropdown(
        label = label,
        options = options,
        selectedOption = if (selectedOption.isNotBlank()) selectedOption else null,
        onOptionSelected = onOptionSelected,
        optionToString = { it },
        modifier = modifier,
        placeholder = placeholder,
        searchPlaceholder = searchPlaceholder,
        enabled = enabled,
        leadingIcon = leadingIcon,
    )
}

@Preview(name = "قائمة قابلة للبحث - فاتح RTL", showBackground = true)
@Composable
private fun SearchableStringDropdownLightPreview() {
    SearchableDropdownPreview(darkTheme = false)
}

@Preview(name = "قائمة قابلة للبحث - داكن RTL", showBackground = true)
@Composable
private fun SearchableStringDropdownDarkPreview() {
    SearchableDropdownPreview(darkTheme = true)
}

@Composable
private fun SearchableDropdownPreview(darkTheme: Boolean) {
    MyApplicationTheme(darkTheme = darkTheme) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            SearchableStringDropdown(
                label = stringResource(R.string.common_8),
                options =
                    listOf(
                        stringResource(R.string.components_searchable_dropdown_5),
                        stringResource(R.string.components_searchable_dropdown_6),
                        stringResource(R.string.components_searchable_dropdown_2),
                    ),
                selectedOption = stringResource(R.string.components_searchable_dropdown_5),
                onOptionSelected = {},
                modifier = Modifier.padding(UiSpacing.large),
            )
        }
    }
}
