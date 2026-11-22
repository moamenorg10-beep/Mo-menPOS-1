package com.moamen.pos.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moamen.pos.R
import com.moamen.pos.ui.theme.MyApplicationTheme
import com.moamen.pos.ui.theme.UiSpacing

@Composable
fun ResponsiveDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 560.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ResponsiveDialogBounds(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .imePadding()
                    .padding(horizontal = UiSpacing.medium, vertical = UiSpacing.medium),
            maxWidth = maxWidth,
            content = content,
        )
    }
}

@Composable
internal fun ResponsiveDialogBounds(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 560.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .widthIn(max = minOf(maxWidth, this.maxWidth))
                    .fillMaxWidth()
                    .heightIn(max = this.maxHeight),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

@Preview(name = "نافذة هاتف RTL - فاتح", widthDp = 360, heightDp = 640, showBackground = true)
@Composable
private fun ResponsiveDialogLightPreview() {
    ResponsiveDialogPreview(darkTheme = false)
}

@Preview(name = "نافذة تابلت RTL - داكن", widthDp = 800, heightDp = 600, showBackground = true)
@Composable
private fun ResponsiveDialogDarkPreview() {
    ResponsiveDialogPreview(darkTheme = true)
}

@Composable
private fun ResponsiveDialogPreview(darkTheme: Boolean) {
    MyApplicationTheme(darkTheme = darkTheme) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            ResponsiveDialogBounds(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(UiSpacing.medium),
            ) {
                Card {
                    Text(
                        text = stringResource(R.string.components_responsive_dialog_1),
                        modifier = Modifier.padding(UiSpacing.large),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}
