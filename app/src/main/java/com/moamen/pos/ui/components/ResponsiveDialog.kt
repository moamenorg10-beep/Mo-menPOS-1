package com.moamen.pos.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable

@Composable
fun ResponsiveDialog(
    onDismissRequest: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    FullScreenWindow(onDismissRequest = onDismissRequest, content = content)
}
