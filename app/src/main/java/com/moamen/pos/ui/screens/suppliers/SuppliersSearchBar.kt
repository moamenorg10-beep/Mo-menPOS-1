package com.moamen.pos.ui.screens.suppliers

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.theme.PosPrimary

/** شريط البحث عن مورد بالاسم أو الهاتف. */
@Composable
fun SuppliersSearchBar(uiState: SuppliersScreenState) {
    // Search Bar
    OutlinedTextField(
        value = uiState.searchQuery,
        onValueChange = { uiState.searchQuery = it },
        placeholder = { Text("بحث عن مورد بالاسم أو الهاتف...", maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "بحث") },
        trailingIcon = {
            if (uiState.searchQuery.isNotEmpty()) {
                IconButton(onClick = { uiState.searchQuery = "" }) {
                    Icon(Icons.Default.Close, contentDescription = "مسح")
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PosPrimary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            ),
    )
}
