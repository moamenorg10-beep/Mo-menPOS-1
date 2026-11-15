// Material Design icons used by this app, copied from Google's Material Design Icons (Apache-2.0).
// Replaces androidx.compose.material:material-icons-extended. Generated from SVG path data;
// do not edit by hand. Icons are declared on Icons.Filled and Icons.AutoMirrored.Filled, so
// call sites such as Icons.Default.Add keep working after an import change.

package com.moamen.pos.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private fun pathNodes(pathData: String) = PathParser().parsePathString(pathData).toNodes()

private fun materialIcon(
    name: String,
    autoMirror: Boolean,
    block: ImageVector.Builder.() -> Unit,
): ImageVector =
    ImageVector
        .Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = autoMirror,
        ).apply(block)
        .build()

private val autoMirroredFilledArrowBack: ImageVector by lazy {
    materialIcon(name = "ArrowBack", autoMirror = true) {
        addPath(pathData = pathNodes("M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z"), fill = SolidColor(Color.Black))
    }
}

private val autoMirroredFilledAssignmentReturn: ImageVector by lazy {
    materialIcon(name = "AssignmentReturn", autoMirror = true) {
        addPath(
            pathData =
                pathNodes(
                    "M19 3h-4.18C14.4 1.84 13.3 1 12 1c-1.3 0-2.4.84-2.82 2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm-7 0c.55 0 1 .45 1 1s-.45 1-1 1-1-.45-1-1 .45-1 1-1zm4 12h-4v3l-5-5 5-5v3h4v4z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val autoMirroredFilledCallSplit: ImageVector by lazy {
    materialIcon(name = "CallSplit", autoMirror = true) {
        addPath(
            pathData =
                pathNodes(
                    "m14 4 2.29 2.29-2.88 2.88 1.42 1.42 2.88-2.88L20 10V4zm-4 0H4v6l2.29-2.29 4.71 4.7V20h2v-8.41l-5.29-5.3z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val autoMirroredFilledHelpOutline: ImageVector by lazy {
    materialIcon(name = "HelpOutline", autoMirror = true) {
        addPath(
            pathData =
                pathNodes(
                    "M11 18h2v-2h-2v2zm1-16C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 18c-4.41 0-8-3.59-8-8s3.59-8 8-8 8 3.59 8 8-3.59 8-8 8zm0-14c-2.21 0-4 1.79-4 4h2c0-1.1.9-2 2-2s2 .9 2 2c0 2-3 1.75-3 5h2c0-2.25 3-2.5 3-5 0-2.21-1.79-4-4-4z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val autoMirroredFilledKeyboardArrowRight: ImageVector by lazy {
    materialIcon(name = "KeyboardArrowRight", autoMirror = true) {
        addPath(pathData = pathNodes("M8.59 16.59 13.17 12 8.59 7.41 10 6l6 6-6 6z"), fill = SolidColor(Color.Black))
    }
}

private val autoMirroredFilledKeyboardReturn: ImageVector by lazy {
    materialIcon(name = "KeyboardReturn", autoMirror = true) {
        addPath(pathData = pathNodes("M19 7v4H5.83l3.58-3.59L8 6l-6 6 6 6 1.41-1.41L5.83 13H21V7z"), fill = SolidColor(Color.Black))
    }
}

private val autoMirroredFilledLogin: ImageVector by lazy {
    materialIcon(name = "Login", autoMirror = true) {
        addPath(
            pathData =
                pathNodes(
                    "M11 7 9.6 8.4l2.6 2.6H2v2h10.2l-2.6 2.6L11 17l5-5-5-5zm9 12h-8v2h8c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2h-8v2h8v14z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val autoMirroredFilledMenuBook: ImageVector by lazy {
    materialIcon(name = "MenuBook", autoMirror = true) {
        addPath(
            pathData =
                pathNodes(
                    "M21 5c-1.11-.35-2.33-.5-3.5-.5-1.95 0-4.05.4-5.5 1.5-1.45-1.1-3.55-1.5-5.5-1.5S2.45 4.9 1 6v14.65c0 .25.25.5.5.5.1 0 .15-.05.25-.05C3.1 20.45 5.05 20 6.5 20c1.95 0 4.05.4 5.5 1.5 1.35-.85 3.8-1.5 5.5-1.5 1.65 0 3.35.3 4.75 1.05.1.05.15.05.25.05.25 0 .5-.25.5-.5V6c-.6-.45-1.25-.75-2-1zm0 13.5c-1.1-.35-2.3-.5-3.5-.5-1.7 0-4.15.65-5.5 1.5V8c1.35-.85 3.8-1.5 5.5-1.5 1.2 0 2.4.15 3.5.5v11.5z",
                ),
            fill = SolidColor(Color.Black),
        )
        addPath(
            pathData =
                pathNodes(
                    "M17.5 10.5c.88 0 1.73.09 2.5.26V9.24c-.79-.15-1.64-.24-2.5-.24-1.7 0-3.24.29-4.5.83v1.66c1.13-.64 2.7-.99 4.5-.99zM13 12.49v1.66c1.13-.64 2.7-.99 4.5-.99.88 0 1.73.09 2.5.26V11.9c-.79-.15-1.64-.24-2.5-.24-1.7 0-3.24.3-4.5.83zm4.5 1.84c-1.7 0-3.24.29-4.5.83v1.66c1.13-.64 2.7-.99 4.5-.99.88 0 1.73.09 2.5.26v-1.52c-.79-.16-1.64-.24-2.5-.24z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val autoMirroredFilledReceiptLong: ImageVector by lazy {
    materialIcon(name = "ReceiptLong", autoMirror = true) {
        addPath(
            pathData =
                pathNodes(
                    "M19.5 3.5 18 2l-1.5 1.5L15 2l-1.5 1.5L12 2l-1.5 1.5L9 2 7.5 3.5 6 2v14H3v3c0 1.66 1.34 3 3 3h12c1.66 0 3-1.34 3-3V2l-1.5 1.5zM19 19c0 .55-.45 1-1 1s-1-.45-1-1v-3H8V5h11v14z",
                ),
            fill = SolidColor(Color.Black),
        )
        addPath(pathData = pathNodes("M9 7h6v2H9zm7 0h2v2h-2zm-7 3h6v2H9zm7 0h2v2h-2z"), fill = SolidColor(Color.Black))
    }
}

private val autoMirroredFilledSend: ImageVector by lazy {
    materialIcon(name = "Send", autoMirror = true) {
        addPath(pathData = pathNodes("M2.01 21 23 12 2.01 3 2 10l15 2-15 2z"), fill = SolidColor(Color.Black))
    }
}

private val autoMirroredFilledTrendingUp: ImageVector by lazy {
    materialIcon(name = "TrendingUp", autoMirror = true) {
        addPath(
            pathData = pathNodes("m16 6 2.29 2.29-4.88 4.88-4-4L2 16.59 3.41 18l6-6 4 4 6.3-6.29L22 12V6z"),
            fill = SolidColor(Color.Black),
        )
    }
}

private val autoMirroredFilledUndo: ImageVector by lazy {
    materialIcon(name = "Undo", autoMirror = true) {
        addPath(
            pathData =
                pathNodes(
                    "M12.5 8c-2.65 0-5.05.99-6.9 2.6L2 7v9h9l-3.62-3.62c1.39-1.16 3.16-1.88 5.12-1.88 3.54 0 6.55 2.31 7.6 5.5l2.37-.78C21.08 11.03 17.15 8 12.5 8z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val autoMirroredFilledVolumeUp: ImageVector by lazy {
    materialIcon(name = "VolumeUp", autoMirror = true) {
        addPath(
            pathData =
                pathNodes(
                    "M3 9v6h4l5 5V4L7 9H3zm13.5 3A4.5 4.5 0 0 0 14 7.97v8.05c1.48-.73 2.5-2.25 2.5-4.02zM14 3.23v2.06c2.89.86 5 3.54 5 6.71s-2.11 5.85-5 6.71v2.06c4.01-.91 7-4.49 7-8.77s-2.99-7.86-7-8.77z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledAccessTime: ImageVector by lazy {
    materialIcon(name = "AccessTime", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M11.99 2C6.47 2 2 6.48 2 12s4.47 10 9.99 10C17.52 22 22 17.52 22 12S17.52 2 11.99 2zM12 20c-4.42 0-8-3.58-8-8s3.58-8 8-8 8 3.58 8 8-3.58 8-8 8z",
                ),
            fill = SolidColor(Color.Black),
        )
        addPath(pathData = pathNodes("M12.5 7H11v6l5.25 3.15.75-1.23-4.5-2.67z"), fill = SolidColor(Color.Black))
    }
}

private val filledAccountBalanceWallet: ImageVector by lazy {
    materialIcon(name = "AccountBalanceWallet", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M21 18v1c0 1.1-.9 2-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h14c1.1 0 2 .9 2 2v1h-9a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h9zm-9-2h10V8H12v8zm4-2.5c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledAdd: ImageVector by lazy {
    materialIcon(name = "Add", autoMirror = false) {
        addPath(pathData = pathNodes("M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z"), fill = SolidColor(Color.Black))
    }
}

private val filledAddPhotoAlternate: ImageVector by lazy {
    materialIcon(name = "AddPhotoAlternate", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M19 7v2.99s-1.99.01-2 0V7h-3s.01-1.99 0-2h3V2h2v3h3v2h-3zm-3 4V8h-3V5H5c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2v-8h-3zM5 19l3-4 2 3 3-4 4 5H5z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledAddShoppingCart: ImageVector by lazy {
    materialIcon(name = "AddShoppingCart", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M11 9h2V6h3V4h-3V1h-2v3H8v2h3v3zm-4 9c-1.1 0-1.99.9-1.99 2S5.9 22 7 22s2-.9 2-2-.9-2-2-2zm10 0c-1.1 0-1.99.9-1.99 2s.89 2 1.99 2 2-.9 2-2-.9-2-2-2zm-9.83-3.25.03-.12.9-1.63h7.45c.75 0 1.41-.41 1.75-1.03l3.86-7.01L19.42 4h-.01l-1.1 2-2.76 5H8.53l-.13-.27L6.16 6l-.95-2-.94-2H1v2h2l3.6 7.59-1.35 2.45c-.16.28-.25.61-.25.96 0 1.1.9 2 2 2h12v-2H7.42c-.13 0-.25-.11-.25-.25z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledAdminPanelSettings: ImageVector by lazy {
    materialIcon(name = "AdminPanelSettings", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M17 11c.34 0 .67.04 1 .09V6.27L10.5 3 3 6.27v4.91c0 4.54 3.2 8.79 7.5 9.82.55-.13 1.08-.32 1.6-.55-.69-.98-1.1-2.17-1.1-3.45 0-3.31 2.69-6 6-6z",
                ),
            fill = SolidColor(Color.Black),
        )
        addPath(
            pathData =
                pathNodes(
                    "M17 13c-2.21 0-4 1.79-4 4s1.79 4 4 4 4-1.79 4-4-1.79-4-4-4zm0 1.38c.62 0 1.12.51 1.12 1.12s-.51 1.12-1.12 1.12-1.12-.51-1.12-1.12.5-1.12 1.12-1.12zm0 5.37c-.93 0-1.74-.46-2.24-1.17.05-.72 1.51-1.08 2.24-1.08s2.19.36 2.24 1.08c-.5.71-1.31 1.17-2.24 1.17z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledArrowDownward: ImageVector by lazy {
    materialIcon(name = "ArrowDownward", autoMirror = false) {
        addPath(pathData = pathNodes("m20 12-1.41-1.41L13 16.17V4h-2v12.17l-5.58-5.59L4 12l8 8 8-8z"), fill = SolidColor(Color.Black))
    }
}

private val filledArrowDropDown: ImageVector by lazy {
    materialIcon(name = "ArrowDropDown", autoMirror = false) {
        addPath(pathData = pathNodes("m7 10 5 5 5-5z"), fill = SolidColor(Color.Black))
    }
}

private val filledArrowUpward: ImageVector by lazy {
    materialIcon(name = "ArrowUpward", autoMirror = false) {
        addPath(pathData = pathNodes("m4 12 1.41 1.41L11 7.83V20h2V7.83l5.58 5.59L20 12l-8-8-8 8z"), fill = SolidColor(Color.Black))
    }
}

private val filledAssessment: ImageVector by lazy {
    materialIcon(name = "Assessment", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zM9 17H7v-7h2v7zm4 0h-2V7h2v10zm4 0h-2v-4h2v4z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledAssignmentReturn: ImageVector by lazy {
    materialIcon(name = "AssignmentReturn", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M19 3h-4.18C14.4 1.84 13.3 1 12 1c-1.3 0-2.4.84-2.82 2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm-7 0c.55 0 1 .45 1 1s-.45 1-1 1-1-.45-1-1 .45-1 1-1zm4 12h-4v3l-5-5 5-5v3h4v4z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledBluetooth: ImageVector by lazy {
    materialIcon(name = "Bluetooth", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M17.71 7.71 12 2h-1v7.59L6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 11 14.41V22h1l5.71-5.71-4.3-4.29 4.3-4.29zM13 5.83l1.88 1.88L13 9.59V5.83zm1.88 10.46L13 18.17v-3.76l1.88 1.88z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledBluetoothConnected: ImageVector by lazy {
    materialIcon(name = "BluetoothConnected", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "m7 12-2-2-2 2 2 2 2-2zm10.71-4.29L12 2h-1v7.59L6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 11 14.41V22h1l5.71-5.71-4.3-4.29 4.3-4.29zM13 5.83l1.88 1.88L13 9.59V5.83zm1.88 10.46L13 18.17v-3.76l1.88 1.88zM19 10l-2 2 2 2 2-2-2-2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledBuild: ImageVector by lazy {
    materialIcon(name = "Build", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "m22.7 19-9.1-9.1c.9-2.3.4-5-1.5-6.9-2-2-5-2.4-7.4-1.3L9 6 6 9 1.6 4.7C.4 7.1.9 10.1 2.9 12.1c1.9 1.9 4.6 2.4 6.9 1.5l9.1 9.1c.4.4 1 .4 1.4 0l2.3-2.3c.5-.4.5-1.1.1-1.4z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledCalculate: ImageVector by lazy {
    materialIcon(name = "Calculate", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm-5.97 4.06L14.09 6l1.41 1.41L16.91 6l1.06 1.06-1.41 1.41 1.41 1.41-1.06 1.06-1.41-1.4-1.41 1.41-1.06-1.06 1.41-1.41-1.41-1.42zm-6.78.66h5v1.5h-5v-1.5zM11.5 16h-2v2H8v-2H6v-1.5h2v-2h1.5v2h2V16zm6.5 1.25h-5v-1.5h5v1.5zm0-2.5h-5v-1.5h5v1.5z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledCalendarMonth: ImageVector by lazy {
    materialIcon(name = "CalendarMonth", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M19 4h-1V2h-2v2H8V2H6v2H5c-1.11 0-1.99.9-1.99 2L3 20a2 2 0 0 0 2 2h14c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 16H5V10h14v10zM9 14H7v-2h2v2zm4 0h-2v-2h2v2zm4 0h-2v-2h2v2zm-8 4H7v-2h2v2zm4 0h-2v-2h2v2zm4 0h-2v-2h2v2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledCameraAlt: ImageVector by lazy {
    materialIcon(name = "CameraAlt", autoMirror = false) {
        addPath(pathData = pathNodes("M8.8 12A3.2 3.2 0 1 0 15.2 12A3.2 3.2 0 1 0 8.8 12Z"), fill = SolidColor(Color.Black))
        addPath(
            pathData =
                pathNodes(
                    "M9 2 7.17 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2h-3.17L15 2H9zm3 15c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledCategory: ImageVector by lazy {
    materialIcon(name = "Category", autoMirror = false) {
        addPath(pathData = pathNodes("m12 2-5.5 9h11z"), fill = SolidColor(Color.Black))
        addPath(pathData = pathNodes("M13 17.5A4.5 4.5 0 1 0 22 17.5A4.5 4.5 0 1 0 13 17.5Z"), fill = SolidColor(Color.Black))
        addPath(pathData = pathNodes("M3 13.5h8v8H3z"), fill = SolidColor(Color.Black))
    }
}

private val filledCheck: ImageVector by lazy {
    materialIcon(name = "Check", autoMirror = false) {
        addPath(pathData = pathNodes("M9 16.17 4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z"), fill = SolidColor(Color.Black))
    }
}

private val filledCheckCircle: ImageVector by lazy {
    materialIcon(name = "CheckCircle", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledClear: ImageVector by lazy {
    materialIcon(name = "Clear", autoMirror = false) {
        addPath(
            pathData = pathNodes("M19 6.41 17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledClose: ImageVector by lazy {
    materialIcon(name = "Close", autoMirror = false) {
        addPath(
            pathData = pathNodes("M19 6.41 17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledCloudDownload: ImageVector by lazy {
    materialIcon(name = "CloudDownload", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M19.35 10.04A7.49 7.49 0 0 0 12 4C9.11 4 6.6 5.64 5.35 8.04A5.994 5.994 0 0 0 0 14c0 3.31 2.69 6 6 6h13c2.76 0 5-2.24 5-5 0-2.64-2.05-4.78-4.65-4.96zM17 13l-5 5-5-5h3V9h4v4h3z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledCloudUpload: ImageVector by lazy {
    materialIcon(name = "CloudUpload", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M19.35 10.04A7.49 7.49 0 0 0 12 4C9.11 4 6.6 5.64 5.35 8.04A5.994 5.994 0 0 0 0 14c0 3.31 2.69 6 6 6h13c2.76 0 5-2.24 5-5 0-2.64-2.05-4.78-4.65-4.96zM14 13v4h-4v-4H7l5-5 5 5h-3z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledContentCopy: ImageVector by lazy {
    materialIcon(name = "ContentCopy", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M16 1H4c-1.1 0-2 .9-2 2v14h2V3h12V1zm3 4H8c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h11c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2zm0 16H8V7h11v14z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledCreditCard: ImageVector by lazy {
    materialIcon(name = "CreditCard", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M20 4H4c-1.11 0-1.99.89-1.99 2L2 18c0 1.11.89 2 2 2h16c1.11 0 2-.89 2-2V6c0-1.11-.89-2-2-2zm0 14H4v-6h16v6zm0-10H4V6h16v2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledDarkMode: ImageVector by lazy {
    materialIcon(name = "DarkMode", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12 3a9 9 0 1 0 9 9c0-.46-.04-.92-.1-1.36a5.389 5.389 0 0 1-4.4 2.26 5.403 5.403 0 0 1-3.14-9.8c-.44-.06-.9-.1-1.36-.1z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledDateRange: ImageVector by lazy {
    materialIcon(name = "DateRange", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M9 11H7v2h2v-2zm4 0h-2v2h2v-2zm4 0h-2v2h2v-2zm2-7h-1V2h-2v2H8V2H6v2H5c-1.11 0-1.99.9-1.99 2L3 20a2 2 0 0 0 2 2h14c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 16H5V9h14v11z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledDelete: ImageVector by lazy {
    materialIcon(name = "Delete", autoMirror = false) {
        addPath(
            pathData = pathNodes("M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z"),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledDeleteForever: ImageVector by lazy {
    materialIcon(name = "DeleteForever", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zm2.46-7.12 1.41-1.41L12 12.59l2.12-2.12 1.41 1.41L13.41 14l2.12 2.12-1.41 1.41L12 15.41l-2.12 2.12-1.41-1.41L10.59 14l-2.13-2.12zM15.5 4l-1-1h-5l-1 1H5v2h14V4z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledDeleteOutline: ImageVector by lazy {
    materialIcon(name = "DeleteOutline", autoMirror = false) {
        addPath(
            pathData = pathNodes("M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM8 9h8v10H8V9zm7.5-5-1-1h-5l-1 1H5v2h14V4z"),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledDiscount: ImageVector by lazy {
    materialIcon(name = "Discount", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12.79 21 3 11.21v2c0 .53.21 1.04.59 1.41l7.79 7.79c.78.78 2.05.78 2.83 0l6.21-6.21c.78-.78.78-2.05 0-2.83L12.79 21z",
                ),
            fill = SolidColor(Color.Black),
        )
        addPath(
            pathData =
                pathNodes(
                    "M11.38 17.41c.78.78 2.05.78 2.83 0l6.21-6.21c.78-.78.78-2.05 0-2.83L12.63.58A2.04 2.04 0 0 0 11.21 0H5C3.9 0 3 .9 3 2v6.21c0 .53.21 1.04.59 1.41l7.79 7.79zM7.25 3a1.25 1.25 0 1 1 0 2.5 1.25 1.25 0 0 1 0-2.5z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledEdit: ImageVector by lazy {
    materialIcon(name = "Edit", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04a.996.996 0 0 0 0-1.41l-2.34-2.34a.996.996 0 0 0-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledEditNotifications: ImageVector by lazy {
    materialIcon(name = "EditNotifications", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "m17.58 6.25 1.77 1.77L14.37 13H12.6v-1.77l4.98-4.98zm3.27-.44-1.06-1.06c-.2-.2-.51-.2-.71 0l-.85.85L20 7.37l.85-.85c.2-.2.2-.52 0-.71zM18 12.2V17h2v2H4v-2h2v-7c0-2.79 1.91-5.14 4.5-5.8v-.7c0-.83.67-1.5 1.5-1.5s1.5.67 1.5 1.5v.7c.82.21 1.57.59 2.21 1.09L10.6 10.4V15h4.6l2.8-2.8zM10 20h4c0 1.1-.9 2-2 2s-2-.9-2-2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledError: ImageVector by lazy {
    materialIcon(name = "Error", autoMirror = false) {
        addPath(
            pathData = pathNodes("M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-2h2v2zm0-4h-2V7h2v6z"),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledExtension: ImageVector by lazy {
    materialIcon(name = "Extension", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M20.5 11H19V7c0-1.1-.9-2-2-2h-4V3.5a2.5 2.5 0 0 0-5 0V5H4c-1.1 0-1.99.9-1.99 2v3.8H3.5c1.49 0 2.7 1.21 2.7 2.7s-1.21 2.7-2.7 2.7H2V20c0 1.1.9 2 2 2h3.8v-1.5c0-1.49 1.21-2.7 2.7-2.7 1.49 0 2.7 1.21 2.7 2.7V22H17c1.1 0 2-.9 2-2v-4h1.5a2.5 2.5 0 0 0 0-5z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledFileDownload: ImageVector by lazy {
    materialIcon(name = "FileDownload", autoMirror = false) {
        addPath(pathData = pathNodes("M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z"), fill = SolidColor(Color.Black))
    }
}

private val filledFileUpload: ImageVector by lazy {
    materialIcon(name = "FileUpload", autoMirror = false) {
        addPath(pathData = pathNodes("M9 16h6v-6h4l-7-7-7 7h4zm-4 2h14v2H5z"), fill = SolidColor(Color.Black))
    }
}

private val filledFilterAlt: ImageVector by lazy {
    materialIcon(name = "FilterAlt", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M4.25 5.61C6.27 8.2 10 13 10 13v6c0 .55.45 1 1 1h2c.55 0 1-.45 1-1v-6s3.72-4.8 5.74-7.39A.998.998 0 0 0 18.95 4H5.04c-.83 0-1.3.95-.79 1.61z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledFlashOff: ImageVector by lazy {
    materialIcon(name = "FlashOff", autoMirror = false) {
        addPath(
            pathData = pathNodes("M3.27 3 2 4.27l5 5V13h3v9l3.58-6.14L17.73 20 19 18.73 3.27 3zM17 10h-4l4-8H7v2.18l8.46 8.46L17 10z"),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledFlashOn: ImageVector by lazy {
    materialIcon(name = "FlashOn", autoMirror = false) {
        addPath(pathData = pathNodes("M7 2v11h3v9l7-12h-4l4-8z"), fill = SolidColor(Color.Black))
    }
}

private val filledFlipCameraAndroid: ImageVector by lazy {
    materialIcon(name = "FlipCameraAndroid", autoMirror = false) {
        addPath(pathData = pathNodes("M9 12c0 1.66 1.34 3 3 3s3-1.34 3-3-1.34-3-3-3-3 1.34-3 3z"), fill = SolidColor(Color.Black))
        addPath(
            pathData =
                pathNodes(
                    "M8 10V8H5.09C6.47 5.61 9.05 4 12 4c3.72 0 6.85 2.56 7.74 6h2.06c-.93-4.56-4.96-8-9.8-8-3.27 0-6.18 1.58-8 4.01V4H2v6h6zm8 4v2h2.91c-1.38 2.39-3.96 4-6.91 4-3.72 0-6.85-2.56-7.74-6H2.2c.93 4.56 4.96 8 9.8 8 3.27 0 6.18-1.58 8-4.01V20h2v-6h-6z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledHistory: ImageVector by lazy {
    materialIcon(name = "History", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M13 3a9 9 0 0 0-9 9H1l3.89 3.89.07.14L9 12H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42A8.954 8.954 0 0 0 13 21a9 9 0 0 0 0-18zm-1 5v5l4.28 2.54.72-1.21-3.5-2.08V8H12z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledHome: ImageVector by lazy {
    materialIcon(name = "Home", autoMirror = false) {
        addPath(pathData = pathNodes("M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z"), fill = SolidColor(Color.Black))
    }
}

private val filledInfo: ImageVector by lazy {
    materialIcon(name = "Info", autoMirror = false) {
        addPath(
            pathData = pathNodes("M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z"),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledInventory: ImageVector by lazy {
    materialIcon(name = "Inventory", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M20 2H4c-1 0-2 .9-2 2v3.01c0 .72.43 1.34 1 1.69V20c0 1.1 1.1 2 2 2h14c.9 0 2-.9 2-2V8.7c.57-.35 1-.97 1-1.69V4c0-1.1-1-2-2-2zm-5 12H9v-2h6v2zm5-7H4V4l16-.02V7z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledInventory2: ImageVector by lazy {
    materialIcon(name = "Inventory2", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M20 2H4c-1 0-2 .9-2 2v3.01c0 .72.43 1.34 1 1.69V20c0 1.1 1.1 2 2 2h14c.9 0 2-.9 2-2V8.7c.57-.35 1-.97 1-1.69V4c0-1.1-1-2-2-2zm-5 12H9v-2h6v2zm5-7H4V4h16v3z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledKey: ImageVector by lazy {
    materialIcon(name = "Key", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M21 10h-8.35A5.99 5.99 0 0 0 7 6c-3.31 0-6 2.69-6 6s2.69 6 6 6a5.99 5.99 0 0 0 5.65-4H13l2 2 2-2 2 2 4-4.04L21 10zM7 15c-1.65 0-3-1.35-3-3s1.35-3 3-3 3 1.35 3 3-1.35 3-3 3z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledKeyboard: ImageVector by lazy {
    materialIcon(name = "Keyboard", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M20 5H4c-1.1 0-1.99.9-1.99 2L2 17c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2zm-9 3h2v2h-2V8zm0 3h2v2h-2v-2zM8 8h2v2H8V8zm0 3h2v2H8v-2zm-1 2H5v-2h2v2zm0-3H5V8h2v2zm9 7H8v-2h8v2zm0-4h-2v-2h2v2zm0-3h-2V8h2v2zm3 3h-2v-2h2v2zm0-3h-2V8h2v2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledKeyboardReturn: ImageVector by lazy {
    materialIcon(name = "KeyboardReturn", autoMirror = false) {
        addPath(pathData = pathNodes("M19 7v4H5.83l3.58-3.59L8 6l-6 6 6 6 1.41-1.41L5.83 13H21V7z"), fill = SolidColor(Color.Black))
    }
}

private val filledLan: ImageVector by lazy {
    materialIcon(name = "Lan", autoMirror = false) {
        addPath(pathData = pathNodes("M13 22h8v-7h-3v-4h-5V9h3V2H8v7h3v2H6v4H3v7h8v-7H8v-2h8v2h-3z"), fill = SolidColor(Color.Black))
    }
}

private val filledLightMode: ImageVector by lazy {
    materialIcon(name = "LightMode", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12 7c-2.76 0-5 2.24-5 5s2.24 5 5 5 5-2.24 5-5-2.24-5-5-5zM2 13h2c.55 0 1-.45 1-1s-.45-1-1-1H2c-.55 0-1 .45-1 1s.45 1 1 1zm18 0h2c.55 0 1-.45 1-1s-.45-1-1-1h-2c-.55 0-1 .45-1 1s.45 1 1 1zM11 2v2c0 .55.45 1 1 1s1-.45 1-1V2c0-.55-.45-1-1-1s-1 .45-1 1zm0 18v2c0 .55.45 1 1 1s1-.45 1-1v-2c0-.55-.45-1-1-1s-1 .45-1 1zM5.99 4.58a.996.996 0 0 0-1.41 0 .996.996 0 0 0 0 1.41l1.06 1.06c.39.39 1.03.39 1.41 0s.39-1.03 0-1.41L5.99 4.58zm12.37 12.37a.996.996 0 0 0-1.41 0 .996.996 0 0 0 0 1.41l1.06 1.06c.39.39 1.03.39 1.41 0a.996.996 0 0 0 0-1.41l-1.06-1.06zm1.06-10.96a.996.996 0 0 0 0-1.41.996.996 0 0 0-1.41 0l-1.06 1.06c-.39.39-.39 1.03 0 1.41s1.03.39 1.41 0l1.06-1.06zM7.05 18.36a.996.996 0 0 0 0-1.41.996.996 0 0 0-1.41 0l-1.06 1.06c-.39.39-.39 1.03 0 1.41s1.03.39 1.41 0l1.06-1.06z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledLocalAtm: ImageVector by lazy {
    materialIcon(name = "LocalAtm", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M11 17h2v-1h1c.55 0 1-.45 1-1v-3c0-.55-.45-1-1-1h-3v-1h4V8h-2V7h-2v1h-1c-.55 0-1 .45-1 1v3c0 .55.45 1 1 1h3v1H9v2h2v1zm9-13H4c-1.11 0-1.99.89-1.99 2L2 18c0 1.11.89 2 2 2h16c1.11 0 2-.89 2-2V6c0-1.11-.89-2-2-2zm0 14H4V6h16v12z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledLocalShipping: ImageVector by lazy {
    materialIcon(name = "LocalShipping", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M20 8h-3V4H3c-1.1 0-2 .9-2 2v11h2c0 1.66 1.34 3 3 3s3-1.34 3-3h6c0 1.66 1.34 3 3 3s3-1.34 3-3h2v-5l-3-4zM6 18.5c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5zm13.5-9 1.96 2.5H17V9.5h2.5zm-1.5 9c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledLocationOn: ImageVector by lazy {
    materialIcon(name = "LocationOn", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12 2C8.13 2 5 5.13 5 9c0 5.25 7 13 7 13s7-7.75 7-13c0-3.87-3.13-7-7-7zm0 9.5a2.5 2.5 0 0 1 0-5 2.5 2.5 0 0 1 0 5z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledLock: ImageVector by lazy {
    materialIcon(name = "Lock", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm-6 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0-1.71 1.39-3.1 3.1-3.1 1.71 0 3.1 1.39 3.1 3.1v2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledLockClock: ImageVector by lazy {
    materialIcon(name = "LockClock", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "m14.5 14.2 2.9 1.7-.8 1.3L13 15v-5h1.5v4.2zM22 14c0 4.41-3.59 8-8 8-2.02 0-3.86-.76-5.27-2H4c-1.15 0-2-.85-2-2V9c0-1.12.89-1.96 2-2v-.5C4 4.01 6.01 2 8.5 2c2.34 0 4.24 1.79 4.46 4.08.34-.05.69-.08 1.04-.08 4.41 0 8 3.59 8 8zM6 7h5v-.74A2.509 2.509 0 0 0 8.5 4 2.5 2.5 0 0 0 6 6.5V7zm14 7c0-3.31-2.69-6-6-6s-6 2.69-6 6 2.69 6 6 6 6-2.69 6-6z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledMenu: ImageVector by lazy {
    materialIcon(name = "Menu", autoMirror = false) {
        addPath(pathData = pathNodes("M3 18h18v-2H3v2zm0-5h18v-2H3v2zm0-7v2h18V6H3z"), fill = SolidColor(Color.Black))
    }
}

private val filledNetworkCheck: ImageVector by lazy {
    materialIcon(name = "NetworkCheck", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M15.9 5c-.17 0-.32.09-.41.23l-.07.15-5.18 11.65c-.16.29-.26.61-.26.96 0 1.11.9 2.01 2.01 2.01.96 0 1.77-.68 1.96-1.59l.01-.03L16.4 5.5c0-.28-.22-.5-.5-.5zM1 9l2 2c2.88-2.88 6.79-4.08 10.53-3.62l1.19-2.68C9.89 3.84 4.74 5.27 1 9zm20 2 2-2a15.367 15.367 0 0 0-5.59-3.57l-.53 2.82c1.5.62 2.9 1.53 4.12 2.75zm-4 4 2-2c-.8-.8-1.7-1.42-2.66-1.89l-.55 2.92c.42.27.83.59 1.21.97zM5 13l2 2a7.1 7.1 0 0 1 4.03-2l1.28-2.88c-2.63-.08-5.3.87-7.31 2.88z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledNotifications: ImageVector by lazy {
    materialIcon(name = "Notifications", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12 22c1.1 0 2-.9 2-2h-4a2 2 0 0 0 2 2zm6-6v-5c0-3.07-1.64-5.64-4.5-6.32V4c0-.83-.67-1.5-1.5-1.5s-1.5.67-1.5 1.5v.68C7.63 5.36 6 7.92 6 11v5l-2 2v1h16v-1l-2-2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledNotificationsActive: ImageVector by lazy {
    materialIcon(name = "NotificationsActive", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M7.58 4.08 6.15 2.65C3.75 4.48 2.17 7.3 2.03 10.5h2a8.445 8.445 0 0 1 3.55-6.42zm12.39 6.42h2c-.15-3.2-1.73-6.02-4.12-7.85l-1.42 1.43a8.495 8.495 0 0 1 3.54 6.42zM18 11c0-3.07-1.64-5.64-4.5-6.32V4c0-.83-.67-1.5-1.5-1.5s-1.5.67-1.5 1.5v.68C7.63 5.36 6 7.92 6 11v5l-2 2v1h16v-1l-2-2v-5zm-6 11c.14 0 .27-.01.4-.04.65-.14 1.18-.58 1.44-1.18.1-.24.15-.5.15-.78h-4c.01 1.1.9 2 2.01 2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledPaid: ImageVector by lazy {
    materialIcon(name = "Paid", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm.88 15.76V19h-1.75v-1.29c-.74-.18-2.39-.77-3.02-2.96l1.65-.67c.06.22.58 2.09 2.4 2.09.93 0 1.98-.48 1.98-1.61 0-.96-.7-1.46-2.28-2.03-1.1-.39-3.35-1.03-3.35-3.31 0-.1.01-2.4 2.62-2.96V5h1.75v1.24c1.84.32 2.51 1.79 2.66 2.23l-1.58.67c-.11-.35-.59-1.34-1.9-1.34-.7 0-1.81.37-1.81 1.39 0 .95.86 1.31 2.64 1.9 2.4.83 3.01 2.05 3.01 3.45 0 2.63-2.5 3.13-3.02 3.22z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledPauseCircle: ImageVector by lazy {
    materialIcon(name = "PauseCircle", autoMirror = false) {
        addPath(
            pathData = pathNodes("M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-1 14H9V8h2v8zm4 0h-2V8h2v8z"),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledPayment: ImageVector by lazy {
    materialIcon(name = "Payment", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M20 4H4c-1.11 0-1.99.89-1.99 2L2 18c0 1.11.89 2 2 2h16c1.11 0 2-.89 2-2V6c0-1.11-.89-2-2-2zm0 14H4v-6h16v6zm0-10H4V6h16v2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledPayments: ImageVector by lazy {
    materialIcon(name = "Payments", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M19 14V6c0-1.1-.9-2-2-2H3c-1.1 0-2 .9-2 2v8c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2zm-9-1c-1.66 0-3-1.34-3-3s1.34-3 3-3 3 1.34 3 3-1.34 3-3 3zm13-6v11c0 1.1-.9 2-2 2H4v-2h17V7h2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledPeople: ImageVector by lazy {
    materialIcon(name = "People", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5c-1.66 0-3 1.34-3 3s1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 2.99-3S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5c0-2.33-4.67-3.5-7-3.5zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledPerson: ImageVector by lazy {
    materialIcon(name = "Person", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledPersonAdd: ImageVector by lazy {
    materialIcon(name = "PersonAdd", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M15 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm-9-2V7H4v3H1v2h3v3h2v-3h3v-2H6zm9 4c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledPersonSearch: ImageVector by lazy {
    materialIcon(name = "PersonSearch", autoMirror = false) {
        addPath(pathData = pathNodes("M6 8A4 4 0 1 0 14 8A4 4 0 1 0 6 8Z"), fill = SolidColor(Color.Black))
        addPath(
            pathData =
                pathNodes(
                    "M10.35 14.01C7.62 13.91 2 15.27 2 18v2h9.54c-2.47-2.76-1.23-5.89-1.19-5.99zm9.08 4.01c.36-.59.57-1.28.57-2.02 0-2.21-1.79-4-4-4s-4 1.79-4 4 1.79 4 4 4c.74 0 1.43-.22 2.02-.57L20.59 22 22 20.59l-2.57-2.57zM16 18c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledPhone: ImageVector by lazy {
    materialIcon(name = "Phone", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M6.62 10.79c1.44 2.83 3.76 5.14 6.59 6.59l2.2-2.2c.27-.27.67-.36 1.02-.24 1.12.37 2.33.57 3.57.57.55 0 1 .45 1 1V20c0 .55-.45 1-1 1-9.39 0-17-7.61-17-17 0-.55.45-1 1-1h3.5c.55 0 1 .45 1 1 0 1.25.2 2.45.57 3.57.11.35.03.74-.25 1.02l-2.2 2.2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledPhoneInTalk: ImageVector by lazy {
    materialIcon(name = "PhoneInTalk", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M20 15.5c-1.25 0-2.45-.2-3.57-.57-.35-.11-.74-.03-1.02.24l-2.2 2.2c-2.83-1.44-5.15-3.75-6.59-6.59l2.2-2.21c.28-.26.36-.65.25-1C8.7 6.45 8.5 5.25 8.5 4c0-.55-.45-1-1-1H4c-.55 0-1 .45-1 1 0 9.39 7.61 17 17 17 .55 0 1-.45 1-1v-3.5c0-.55-.45-1-1-1zM19 12h2c0-4.97-4.03-9-9-9v2c3.87 0 7 3.13 7 7zm-4 0h2c0-2.76-2.24-5-5-5v2c1.66 0 3 1.34 3 3z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledPlayArrow: ImageVector by lazy {
    materialIcon(name = "PlayArrow", autoMirror = false) {
        addPath(pathData = pathNodes("M8 5v14l11-7z"), fill = SolidColor(Color.Black))
    }
}

private val filledPointOfSale: ImageVector by lazy {
    materialIcon(name = "PointOfSale", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M17 2H7c-1.1 0-2 .9-2 2v2c0 1.1.9 2 2 2h10c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm0 4H7V4h10v2zm3 16H4c-1.1 0-2-.9-2-2v-1h20v1c0 1.1-.9 2-2 2zm-1.47-11.81A2.008 2.008 0 0 0 16.7 9H7.3c-.79 0-1.51.47-1.83 1.19L2 18h20l-3.47-7.81zM9.5 16h-1c-.28 0-.5-.22-.5-.5s.22-.5.5-.5h1c.28 0 .5.22.5.5s-.22.5-.5.5zm0-2h-1c-.28 0-.5-.22-.5-.5s.22-.5.5-.5h1c.28 0 .5.22.5.5s-.22.5-.5.5zm0-2h-1c-.28 0-.5-.22-.5-.5s.22-.5.5-.5h1c.28 0 .5.22.5.5s-.22.5-.5.5zm3 4h-1c-.28 0-.5-.22-.5-.5s.22-.5.5-.5h1c.28 0 .5.22.5.5s-.22.5-.5.5zm0-2h-1c-.28 0-.5-.22-.5-.5s.22-.5.5-.5h1c.28 0 .5.22.5.5s-.22.5-.5.5zm0-2h-1c-.28 0-.5-.22-.5-.5s.22-.5.5-.5h1c.28 0 .5.22.5.5s-.22.5-.5.5zm3 4h-1c-.28 0-.5-.22-.5-.5s.22-.5.5-.5h1c.28 0 .5.22.5.5s-.22.5-.5.5zm0-2h-1c-.28 0-.5-.22-.5-.5s.22-.5.5-.5h1c.28 0 .5.22.5.5s-.22.5-.5.5zm0-2h-1c-.28 0-.5-.22-.5-.5s.22-.5.5-.5h1c.28 0 .5.22.5.5s-.22.5-.5.5z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledPreview: ImageVector by lazy {
    materialIcon(name = "Preview", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M19 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14c1.1 0 2-.9 2-2V5a2 2 0 0 0-2-2zm0 16H5V7h14v12zm-5.5-6c0 .83-.67 1.5-1.5 1.5s-1.5-.67-1.5-1.5.67-1.5 1.5-1.5 1.5.67 1.5 1.5zM12 9c-2.73 0-5.06 1.66-6 4 .94 2.34 3.27 4 6 4s5.06-1.66 6-4c-.94-2.34-3.27-4-6-4zm0 6.5a2.5 2.5 0 0 1 0-5 2.5 2.5 0 0 1 0 5z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledPrint: ImageVector by lazy {
    materialIcon(name = "Print", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M19 8H5c-1.66 0-3 1.34-3 3v6h4v4h12v-4h4v-6c0-1.66-1.34-3-3-3zm-3 11H8v-5h8v5zm3-7c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1zm-1-9H6v4h12V3z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledQrCode: ImageVector by lazy {
    materialIcon(name = "QrCode", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M3 11h8V3H3v8zm2-6h4v4H5V5zM3 21h8v-8H3v8zm2-6h4v4H5v-4zm8-12v8h8V3h-8zm6 6h-4V5h4v4zm0 10h2v2h-2zm-6-6h2v2h-2zm2 2h2v2h-2zm-2 2h2v2h-2zm2 2h2v2h-2zm2-2h2v2h-2zm0-4h2v2h-2zm2 2h2v2h-2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledQrCodeScanner: ImageVector by lazy {
    materialIcon(name = "QrCodeScanner", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M9.5 6.5v3h-3v-3h3M11 5H5v6h6V5zm-1.5 9.5v3h-3v-3h3M11 13H5v6h6v-6zm6.5-6.5v3h-3v-3h3M19 5h-6v6h6V5zm-6 8h1.5v1.5H13V13zm1.5 1.5H16V16h-1.5v-1.5zM16 13h1.5v1.5H16V13zm-3 3h1.5v1.5H13V16zm1.5 1.5H16V19h-1.5v-1.5zM16 16h1.5v1.5H16V16zm1.5-1.5H19V16h-1.5v-1.5zm0 3H19V19h-1.5v-1.5zM22 7h-2V4h-3V2h5v5zm0 15v-5h-2v3h-3v2h5zM2 22h5v-2H4v-3H2v5zM2 2v5h2V4h3V2H2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledReceipt: ImageVector by lazy {
    materialIcon(name = "Receipt", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M18 17H6v-2h12v2zm0-4H6v-2h12v2zm0-4H6V7h12v2zM3 22l1.5-1.5L6 22l1.5-1.5L9 22l1.5-1.5L12 22l1.5-1.5L15 22l1.5-1.5L18 22l1.5-1.5L21 22V2l-1.5 1.5L18 2l-1.5 1.5L15 2l-1.5 1.5L12 2l-1.5 1.5L9 2 7.5 3.5 6 2 4.5 3.5 3 2v20z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledReceiptLong: ImageVector by lazy {
    materialIcon(name = "ReceiptLong", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M19.5 3.5 18 2l-1.5 1.5L15 2l-1.5 1.5L12 2l-1.5 1.5L9 2 7.5 3.5 6 2v14H3v3c0 1.66 1.34 3 3 3h12c1.66 0 3-1.34 3-3V2l-1.5 1.5zM19 19c0 .55-.45 1-1 1s-1-.45-1-1v-3H8V5h11v14z",
                ),
            fill = SolidColor(Color.Black),
        )
        addPath(pathData = pathNodes("M9 7h6v2H9zm7 0h2v2h-2zm-7 3h6v2H9zm7 0h2v2h-2z"), fill = SolidColor(Color.Black))
    }
}

private val filledRefresh: ImageVector by lazy {
    materialIcon(name = "Refresh", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M17.65 6.35A7.958 7.958 0 0 0 12 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08A5.99 5.99 0 0 1 12 18c-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledRemove: ImageVector by lazy {
    materialIcon(name = "Remove", autoMirror = false) {
        addPath(pathData = pathNodes("M19 13H5v-2h14v2z"), fill = SolidColor(Color.Black))
    }
}

private val filledRemoveCircleOutline: ImageVector by lazy {
    materialIcon(name = "RemoveCircleOutline", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M7 11v2h10v-2H7zm5-9C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 18c-4.41 0-8-3.59-8-8s3.59-8 8-8 8 3.59 8 8-3.59 8-8 8z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledRemoveShoppingCart: ImageVector by lazy {
    materialIcon(name = "RemoveShoppingCart", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M22.73 22.73 2.77 2.77 2 2l-.73-.73L0 2.54l4.39 4.39 2.21 4.66-1.35 2.45c-.16.28-.25.61-.25.96 0 1.1.9 2 2 2h7.46l1.38 1.38A1.997 1.997 0 0 0 17 22c.67 0 1.26-.33 1.62-.84L21.46 24l1.27-1.27zM7.42 15c-.14 0-.25-.11-.25-.25l.03-.12.9-1.63h2.36l2 2H7.42zm8.13-2c.75 0 1.41-.41 1.75-1.03l3.58-6.49A1.003 1.003 0 0 0 20 4H6.54l9.01 9zM7 18c-1.1 0-1.99.9-1.99 2S5.9 22 7 22s2-.9 2-2-.9-2-2-2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledRestartAlt: ImageVector by lazy {
    materialIcon(name = "RestartAlt", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12 5V2L8 6l4 4V7c3.31 0 6 2.69 6 6 0 2.97-2.17 5.43-5 5.91v2.02c3.95-.49 7-3.85 7-7.93 0-4.42-3.58-8-8-8zm-6 8c0-1.65.67-3.15 1.76-4.24L6.34 7.34A8.014 8.014 0 0 0 4 13c0 4.08 3.05 7.44 7 7.93v-2.02c-2.83-.48-5-2.94-5-5.91z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledRestaurant: ImageVector by lazy {
    materialIcon(name = "Restaurant", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M11 9H9V2H7v7H5V2H3v7c0 2.12 1.66 3.84 3.75 3.97V22h2.5v-9.03C11.34 12.84 13 11.12 13 9V2h-2v7zm5-3v8h2.5v8H21V2c-2.76 0-5 2.24-5 4z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledSave: ImageVector by lazy {
    materialIcon(name = "Save", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M17 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14c1.1 0 2-.9 2-2V7l-4-4zm-5 16c-1.66 0-3-1.34-3-3s1.34-3 3-3 3 1.34 3 3-1.34 3-3 3zm3-10H5V5h10v4z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledSearch: ImageVector by lazy {
    materialIcon(name = "Search", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M15.5 14h-.79l-.28-.27A6.471 6.471 0 0 0 16 9.5 6.5 6.5 0 1 0 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledSecurity: ImageVector by lazy {
    materialIcon(name = "Security", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12 1 3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4zm0 10.99h7c-.53 4.12-3.28 7.79-7 8.94V12H5V6.3l7-3.11v8.8z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledSettings: ImageVector by lazy {
    materialIcon(name = "Settings", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58a.49.49 0 0 0 .12-.61l-1.92-3.32a.488.488 0 0 0-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54a.484.484 0 0 0-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58a.49.49 0 0 0-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledSettingsBackupRestore: ImageVector by lazy {
    materialIcon(name = "SettingsBackupRestore", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M14 12c0-1.1-.9-2-2-2s-2 .9-2 2 .9 2 2 2 2-.9 2-2zm-2-9a9 9 0 0 0-9 9H0l4 4 4-4H5c0-3.87 3.13-7 7-7s7 3.13 7 7a6.995 6.995 0 0 1-11.06 5.7l-1.42 1.44A9 9 0 1 0 12 3z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledSettingsSuggest: ImageVector by lazy {
    materialIcon(name = "SettingsSuggest", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M17.41 6.59 15 5.5l2.41-1.09L18.5 2l1.09 2.41L22 5.5l-2.41 1.09L18.5 9l-1.09-2.41zm3.87 6.13L20.5 11l-.78 1.72-1.72.78 1.72.78.78 1.72.78-1.72L23 13.5l-1.72-.78zm-5.04 1.65 1.94 1.47-2.5 4.33-2.24-.94c-.2.13-.42.26-.64.37l-.3 2.4h-5l-.3-2.41c-.22-.11-.43-.23-.64-.37l-2.24.94-2.5-4.33 1.94-1.47c-.01-.11-.01-.24-.01-.36s0-.25.01-.37l-1.94-1.47 2.5-4.33 2.24.94c.2-.13.42-.26.64-.37L7.5 6h5l.3 2.41c.22.11.43.23.64.37l2.24-.94 2.5 4.33-1.94 1.47c.01.12.01.24.01.37s0 .24-.01.36zM13 14c0-1.66-1.34-3-3-3s-3 1.34-3 3 1.34 3 3 3 3-1.34 3-3z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledShare: ImageVector by lazy {
    materialIcon(name = "Share", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M18 16.08c-.76 0-1.44.3-1.96.77L8.91 12.7c.05-.23.09-.46.09-.7s-.04-.47-.09-.7l7.05-4.11c.54.5 1.25.81 2.04.81 1.66 0 3-1.34 3-3s-1.34-3-3-3-3 1.34-3 3c0 .24.04.47.09.7L8.04 9.81C7.5 9.31 6.79 9 6 9c-1.66 0-3 1.34-3 3s1.34 3 3 3c.79 0 1.5-.31 2.04-.81l7.12 4.16c-.05.21-.08.43-.08.65 0 1.61 1.31 2.92 2.92 2.92 1.61 0 2.92-1.31 2.92-2.92s-1.31-2.92-2.92-2.92z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledShield: ImageVector by lazy {
    materialIcon(name = "Shield", autoMirror = false) {
        addPath(pathData = pathNodes("M12 1 3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4z"), fill = SolidColor(Color.Black))
    }
}

private val filledShoppingBag: ImageVector by lazy {
    materialIcon(name = "ShoppingBag", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M18 6h-2c0-2.21-1.79-4-4-4S8 3.79 8 6H6c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2zm-8 4c0 .55-.45 1-1 1s-1-.45-1-1V8h2v2zm2-6c1.1 0 2 .9 2 2h-4c0-1.1.9-2 2-2zm4 6c0 .55-.45 1-1 1s-1-.45-1-1V8h2v2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledShoppingCart: ImageVector by lazy {
    materialIcon(name = "ShoppingCart", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M7 18c-1.1 0-1.99.9-1.99 2S5.9 22 7 22s2-.9 2-2-.9-2-2-2zM1 2v2h2l3.6 7.59-1.35 2.45c-.16.28-.25.61-.25.96 0 1.1.9 2 2 2h12v-2H7.42c-.14 0-.25-.11-.25-.25l.03-.12.9-1.63h7.45c.75 0 1.41-.41 1.75-1.03l3.58-6.49A1.003 1.003 0 0 0 20 4H5.21l-.94-2H1zm16 16c-1.1 0-1.99.9-1.99 2s.89 2 1.99 2 2-.9 2-2-.9-2-2-2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledStar: ImageVector by lazy {
    materialIcon(name = "Star", autoMirror = false) {
        addPath(
            pathData = pathNodes("M12 17.27 18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z"),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledStore: ImageVector by lazy {
    materialIcon(name = "Store", autoMirror = false) {
        addPath(
            pathData = pathNodes("M20 4H4v2h16V4zm1 10v-2l-1-5H4l-1 5v2h1v6h10v-6h4v6h2v-6h1zm-9 4H6v-4h6v4z"),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledStorefront: ImageVector by lazy {
    materialIcon(name = "Storefront", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "m21.9 8.89-1.05-4.37c-.22-.9-1-1.52-1.91-1.52H5.05c-.9 0-1.69.63-1.9 1.52L2.1 8.89c-.24 1.02-.02 2.06.62 2.88.08.11.19.19.28.29V19c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2v-6.94c.09-.09.2-.18.28-.28.64-.82.87-1.87.62-2.89zm-2.99-3.9 1.05 4.37c.1.42.01.84-.25 1.17-.14.18-.44.47-.94.47-.61 0-1.14-.49-1.21-1.14L16.98 5l1.93-.01zM13 5h1.96l.54 4.52c.05.39-.07.78-.33 1.07-.22.26-.54.41-.95.41-.67 0-1.22-.59-1.22-1.31V5zM8.49 9.52 9.04 5H11v4.69c0 .72-.55 1.31-1.29 1.31-.34 0-.65-.15-.89-.41a1.42 1.42 0 0 1-.33-1.07zm-4.45-.16L5.05 5h1.97l-.58 4.86c-.08.65-.6 1.14-1.21 1.14-.49 0-.8-.29-.93-.47-.27-.32-.36-.75-.26-1.17zM5 19v-6.03c.08.01.15.03.23.03.87 0 1.66-.36 2.24-.95.6.6 1.4.95 2.31.95.87 0 1.65-.36 2.23-.93.59.57 1.39.93 2.29.93.84 0 1.64-.35 2.24-.95.58.59 1.37.95 2.24.95.08 0 .15-.02.23-.03V19H5z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledStraighten: ImageVector by lazy {
    materialIcon(name = "Straighten", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M21 6H3c-1.1 0-2 .9-2 2v8c0 1.1.9 2 2 2h18c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2zm0 10H3V8h2v4h2V8h2v4h2V8h2v4h2V8h2v4h2V8h2v8z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledSwapHoriz: ImageVector by lazy {
    materialIcon(name = "SwapHoriz", autoMirror = false) {
        addPath(
            pathData = pathNodes("M6.99 11 3 15l3.99 4v-3H14v-2H6.99v-3zM21 9l-3.99-4v3H10v2h7.01v3L21 9z"),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledSync: ImageVector by lazy {
    materialIcon(name = "Sync", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12 4V1L8 5l4 4V6c3.31 0 6 2.69 6 6 0 1.01-.25 1.97-.7 2.8l1.46 1.46A7.93 7.93 0 0 0 20 12c0-4.42-3.58-8-8-8zm0 14c-3.31 0-6-2.69-6-6 0-1.01.25-1.97.7-2.8L5.24 7.74A7.93 7.93 0 0 0 4 12c0 4.42 3.58 8 8 8v3l4-4-4-4v3z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledTune: ImageVector by lazy {
    materialIcon(name = "Tune", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7zm14 4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledUpgrade: ImageVector by lazy {
    materialIcon(name = "Upgrade", autoMirror = false) {
        addPath(pathData = pathNodes("M16 18v2H8v-2h8zM11 7.99V16h2V7.99h3L12 4 8 7.99h3z"), fill = SolidColor(Color.Black))
    }
}

private val filledUsb: ImageVector by lazy {
    materialIcon(name = "Usb", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M15 7v4h1v2h-3V5h2l-3-4-3 4h2v8H8v-2.07c.7-.37 1.2-1.08 1.2-1.93 0-1.21-.99-2.2-2.2-2.2-1.21 0-2.2.99-2.2 2.2 0 .85.5 1.56 1.2 1.93V13c0 1.11.89 2 2 2h3v3.05c-.71.37-1.2 1.1-1.2 1.95a2.2 2.2 0 0 0 4.4 0c0-.85-.49-1.58-1.2-1.95V15h3c1.11 0 2-.89 2-2v-2h1V7h-4z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledVerified: ImageVector by lazy {
    materialIcon(name = "Verified", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "m23 12-2.44-2.79.34-3.69-3.61-.82-1.89-3.2L12 2.96 8.6 1.5 6.71 4.69 3.1 5.5l.34 3.7L1 12l2.44 2.79-.34 3.7 3.61.82L8.6 22.5l3.4-1.47 3.4 1.46 1.89-3.19 3.61-.82-.34-3.69L23 12zm-12.91 4.72-3.8-3.81 1.48-1.48 2.32 2.33 5.85-5.87 1.48 1.48-7.33 7.35z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledVisibility: ImageVector by lazy {
    materialIcon(name = "Visibility", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5zM12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledVisibilityOff: ImageVector by lazy {
    materialIcon(name = "VisibilityOff", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12 7c2.76 0 5 2.24 5 5 0 .65-.13 1.26-.36 1.83l2.92 2.92c1.51-1.26 2.7-2.89 3.43-4.75-1.73-4.39-6-7.5-11-7.5-1.4 0-2.74.25-3.98.7l2.16 2.16C10.74 7.13 11.35 7 12 7zM2 4.27l2.28 2.28.46.46A11.804 11.804 0 0 0 1 12c1.73 4.39 6 7.5 11 7.5 1.55 0 3.03-.3 4.38-.84l.42.42L19.73 22 21 20.73 3.27 3 2 4.27zM7.53 9.8l1.55 1.55c-.05.21-.08.43-.08.65 0 1.66 1.34 3 3 3 .22 0 .44-.03.65-.08l1.55 1.55c-.67.33-1.41.53-2.2.53-2.76 0-5-2.24-5-5 0-.79.2-1.53.53-2.2zm4.31-.78 3.15 3.15.02-.16c0-1.66-1.34-3-3-3l-.17.01z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledVpnKey: ImageVector by lazy {
    materialIcon(name = "VpnKey", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "M12.65 10A5.99 5.99 0 0 0 7 6c-3.31 0-6 2.69-6 6s2.69 6 6 6a5.99 5.99 0 0 0 5.65-4H17v4h4v-4h2v-4H12.65zM7 14c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

private val filledWarning: ImageVector by lazy {
    materialIcon(name = "Warning", autoMirror = false) {
        addPath(pathData = pathNodes("M1 21h22L12 2 1 21zm12-3h-2v-2h2v2zm0-4h-2v-4h2v4z"), fill = SolidColor(Color.Black))
    }
}

private val filledWifi: ImageVector by lazy {
    materialIcon(name = "Wifi", autoMirror = false) {
        addPath(
            pathData =
                pathNodes(
                    "m1 9 2 2c4.97-4.97 13.03-4.97 18 0l2-2C16.93 2.93 7.08 2.93 1 9zm8 8 3 3 3-3a4.237 4.237 0 0 0-6 0zm-4-4 2 2a7.074 7.074 0 0 1 10 0l2-2C15.14 9.14 8.87 9.14 5 13z",
                ),
            fill = SolidColor(Color.Black),
        )
    }
}

val Icons.AutoMirrored.Filled.ArrowBack: ImageVector
    get() = autoMirroredFilledArrowBack

val Icons.AutoMirrored.Filled.AssignmentReturn: ImageVector
    get() = autoMirroredFilledAssignmentReturn

val Icons.AutoMirrored.Filled.CallSplit: ImageVector
    get() = autoMirroredFilledCallSplit

val Icons.AutoMirrored.Filled.HelpOutline: ImageVector
    get() = autoMirroredFilledHelpOutline

val Icons.AutoMirrored.Filled.KeyboardArrowRight: ImageVector
    get() = autoMirroredFilledKeyboardArrowRight

val Icons.AutoMirrored.Filled.KeyboardReturn: ImageVector
    get() = autoMirroredFilledKeyboardReturn

val Icons.AutoMirrored.Filled.Login: ImageVector
    get() = autoMirroredFilledLogin

val Icons.AutoMirrored.Filled.MenuBook: ImageVector
    get() = autoMirroredFilledMenuBook

val Icons.AutoMirrored.Filled.ReceiptLong: ImageVector
    get() = autoMirroredFilledReceiptLong

val Icons.AutoMirrored.Filled.Send: ImageVector
    get() = autoMirroredFilledSend

val Icons.AutoMirrored.Filled.TrendingUp: ImageVector
    get() = autoMirroredFilledTrendingUp

val Icons.AutoMirrored.Filled.Undo: ImageVector
    get() = autoMirroredFilledUndo

val Icons.AutoMirrored.Filled.VolumeUp: ImageVector
    get() = autoMirroredFilledVolumeUp

val Icons.Filled.AccessTime: ImageVector
    get() = filledAccessTime

val Icons.Filled.AccountBalanceWallet: ImageVector
    get() = filledAccountBalanceWallet

val Icons.Filled.Add: ImageVector
    get() = filledAdd

val Icons.Filled.AddPhotoAlternate: ImageVector
    get() = filledAddPhotoAlternate

val Icons.Filled.AddShoppingCart: ImageVector
    get() = filledAddShoppingCart

val Icons.Filled.AdminPanelSettings: ImageVector
    get() = filledAdminPanelSettings

val Icons.Filled.ArrowDownward: ImageVector
    get() = filledArrowDownward

val Icons.Filled.ArrowDropDown: ImageVector
    get() = filledArrowDropDown

val Icons.Filled.ArrowUpward: ImageVector
    get() = filledArrowUpward

val Icons.Filled.Assessment: ImageVector
    get() = filledAssessment

val Icons.Filled.AssignmentReturn: ImageVector
    get() = filledAssignmentReturn

val Icons.Filled.Bluetooth: ImageVector
    get() = filledBluetooth

val Icons.Filled.BluetoothConnected: ImageVector
    get() = filledBluetoothConnected

val Icons.Filled.Build: ImageVector
    get() = filledBuild

val Icons.Filled.Calculate: ImageVector
    get() = filledCalculate

val Icons.Filled.CalendarMonth: ImageVector
    get() = filledCalendarMonth

val Icons.Filled.CameraAlt: ImageVector
    get() = filledCameraAlt

val Icons.Filled.Category: ImageVector
    get() = filledCategory

val Icons.Filled.Check: ImageVector
    get() = filledCheck

val Icons.Filled.CheckCircle: ImageVector
    get() = filledCheckCircle

val Icons.Filled.Clear: ImageVector
    get() = filledClear

val Icons.Filled.Close: ImageVector
    get() = filledClose

val Icons.Filled.CloudDownload: ImageVector
    get() = filledCloudDownload

val Icons.Filled.CloudUpload: ImageVector
    get() = filledCloudUpload

val Icons.Filled.ContentCopy: ImageVector
    get() = filledContentCopy

val Icons.Filled.CreditCard: ImageVector
    get() = filledCreditCard

val Icons.Filled.DarkMode: ImageVector
    get() = filledDarkMode

val Icons.Filled.DateRange: ImageVector
    get() = filledDateRange

val Icons.Filled.Delete: ImageVector
    get() = filledDelete

val Icons.Filled.DeleteForever: ImageVector
    get() = filledDeleteForever

val Icons.Filled.DeleteOutline: ImageVector
    get() = filledDeleteOutline

val Icons.Filled.Discount: ImageVector
    get() = filledDiscount

val Icons.Filled.Edit: ImageVector
    get() = filledEdit

val Icons.Filled.EditNotifications: ImageVector
    get() = filledEditNotifications

val Icons.Filled.Error: ImageVector
    get() = filledError

val Icons.Filled.Extension: ImageVector
    get() = filledExtension

val Icons.Filled.FileDownload: ImageVector
    get() = filledFileDownload

val Icons.Filled.FileUpload: ImageVector
    get() = filledFileUpload

val Icons.Filled.FilterAlt: ImageVector
    get() = filledFilterAlt

val Icons.Filled.FlashOff: ImageVector
    get() = filledFlashOff

val Icons.Filled.FlashOn: ImageVector
    get() = filledFlashOn

val Icons.Filled.FlipCameraAndroid: ImageVector
    get() = filledFlipCameraAndroid

val Icons.Filled.History: ImageVector
    get() = filledHistory

val Icons.Filled.Home: ImageVector
    get() = filledHome

val Icons.Filled.Info: ImageVector
    get() = filledInfo

val Icons.Filled.Inventory: ImageVector
    get() = filledInventory

val Icons.Filled.Inventory2: ImageVector
    get() = filledInventory2

val Icons.Filled.Key: ImageVector
    get() = filledKey

val Icons.Filled.Keyboard: ImageVector
    get() = filledKeyboard

val Icons.Filled.KeyboardReturn: ImageVector
    get() = filledKeyboardReturn

val Icons.Filled.Lan: ImageVector
    get() = filledLan

val Icons.Filled.LightMode: ImageVector
    get() = filledLightMode

val Icons.Filled.LocalAtm: ImageVector
    get() = filledLocalAtm

val Icons.Filled.LocalShipping: ImageVector
    get() = filledLocalShipping

val Icons.Filled.LocationOn: ImageVector
    get() = filledLocationOn

val Icons.Filled.Lock: ImageVector
    get() = filledLock

val Icons.Filled.LockClock: ImageVector
    get() = filledLockClock

val Icons.Filled.Menu: ImageVector
    get() = filledMenu

val Icons.Filled.NetworkCheck: ImageVector
    get() = filledNetworkCheck

val Icons.Filled.Notifications: ImageVector
    get() = filledNotifications

val Icons.Filled.NotificationsActive: ImageVector
    get() = filledNotificationsActive

val Icons.Filled.Paid: ImageVector
    get() = filledPaid

val Icons.Filled.PauseCircle: ImageVector
    get() = filledPauseCircle

val Icons.Filled.Payment: ImageVector
    get() = filledPayment

val Icons.Filled.Payments: ImageVector
    get() = filledPayments

val Icons.Filled.People: ImageVector
    get() = filledPeople

val Icons.Filled.Person: ImageVector
    get() = filledPerson

val Icons.Filled.PersonAdd: ImageVector
    get() = filledPersonAdd

val Icons.Filled.PersonSearch: ImageVector
    get() = filledPersonSearch

val Icons.Filled.Phone: ImageVector
    get() = filledPhone

val Icons.Filled.PhoneInTalk: ImageVector
    get() = filledPhoneInTalk

val Icons.Filled.PlayArrow: ImageVector
    get() = filledPlayArrow

val Icons.Filled.PointOfSale: ImageVector
    get() = filledPointOfSale

val Icons.Filled.Preview: ImageVector
    get() = filledPreview

val Icons.Filled.Print: ImageVector
    get() = filledPrint

val Icons.Filled.QrCode: ImageVector
    get() = filledQrCode

val Icons.Filled.QrCodeScanner: ImageVector
    get() = filledQrCodeScanner

val Icons.Filled.Receipt: ImageVector
    get() = filledReceipt

val Icons.Filled.ReceiptLong: ImageVector
    get() = filledReceiptLong

val Icons.Filled.Refresh: ImageVector
    get() = filledRefresh

val Icons.Filled.Remove: ImageVector
    get() = filledRemove

val Icons.Filled.RemoveCircleOutline: ImageVector
    get() = filledRemoveCircleOutline

val Icons.Filled.RemoveShoppingCart: ImageVector
    get() = filledRemoveShoppingCart

val Icons.Filled.RestartAlt: ImageVector
    get() = filledRestartAlt

val Icons.Filled.Restaurant: ImageVector
    get() = filledRestaurant

val Icons.Filled.Save: ImageVector
    get() = filledSave

val Icons.Filled.Search: ImageVector
    get() = filledSearch

val Icons.Filled.Security: ImageVector
    get() = filledSecurity

val Icons.Filled.Settings: ImageVector
    get() = filledSettings

val Icons.Filled.SettingsBackupRestore: ImageVector
    get() = filledSettingsBackupRestore

val Icons.Filled.SettingsSuggest: ImageVector
    get() = filledSettingsSuggest

val Icons.Filled.Share: ImageVector
    get() = filledShare

val Icons.Filled.Shield: ImageVector
    get() = filledShield

val Icons.Filled.ShoppingBag: ImageVector
    get() = filledShoppingBag

val Icons.Filled.ShoppingCart: ImageVector
    get() = filledShoppingCart

val Icons.Filled.Star: ImageVector
    get() = filledStar

val Icons.Filled.Store: ImageVector
    get() = filledStore

val Icons.Filled.Storefront: ImageVector
    get() = filledStorefront

val Icons.Filled.Straighten: ImageVector
    get() = filledStraighten

val Icons.Filled.SwapHoriz: ImageVector
    get() = filledSwapHoriz

val Icons.Filled.Sync: ImageVector
    get() = filledSync

val Icons.Filled.Tune: ImageVector
    get() = filledTune

val Icons.Filled.Upgrade: ImageVector
    get() = filledUpgrade

val Icons.Filled.Usb: ImageVector
    get() = filledUsb

val Icons.Filled.Verified: ImageVector
    get() = filledVerified

val Icons.Filled.Visibility: ImageVector
    get() = filledVisibility

val Icons.Filled.VisibilityOff: ImageVector
    get() = filledVisibilityOff

val Icons.Filled.VpnKey: ImageVector
    get() = filledVpnKey

val Icons.Filled.Warning: ImageVector
    get() = filledWarning

val Icons.Filled.Wifi: ImageVector
    get() = filledWifi
