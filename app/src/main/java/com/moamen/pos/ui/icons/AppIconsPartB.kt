package com.moamen.pos.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector

internal val filledDeleteForever: ImageVector by lazy {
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

internal val filledDeleteOutline: ImageVector by lazy {
    materialIcon(name = "DeleteOutline", autoMirror = false) {
        addPath(
            pathData = pathNodes("M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM8 9h8v10H8V9zm7.5-5-1-1h-5l-1 1H5v2h14V4z"),
            fill = SolidColor(Color.Black),
        )
    }
}

internal val filledDiscount: ImageVector by lazy {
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

internal val filledEdit: ImageVector by lazy {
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

internal val filledEditNotifications: ImageVector by lazy {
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

internal val filledError: ImageVector by lazy {
    materialIcon(name = "Error", autoMirror = false) {
        addPath(
            pathData = pathNodes("M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-2h2v2zm0-4h-2V7h2v6z"),
            fill = SolidColor(Color.Black),
        )
    }
}

internal val filledExtension: ImageVector by lazy {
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

internal val filledFileDownload: ImageVector by lazy {
    materialIcon(name = "FileDownload", autoMirror = false) {
        addPath(pathData = pathNodes("M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z"), fill = SolidColor(Color.Black))
    }
}

internal val filledFileUpload: ImageVector by lazy {
    materialIcon(name = "FileUpload", autoMirror = false) {
        addPath(pathData = pathNodes("M9 16h6v-6h4l-7-7-7 7h4zm-4 2h14v2H5z"), fill = SolidColor(Color.Black))
    }
}

internal val filledFilterAlt: ImageVector by lazy {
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

internal val filledFlashOff: ImageVector by lazy {
    materialIcon(name = "FlashOff", autoMirror = false) {
        addPath(
            pathData = pathNodes("M3.27 3 2 4.27l5 5V13h3v9l3.58-6.14L17.73 20 19 18.73 3.27 3zM17 10h-4l4-8H7v2.18l8.46 8.46L17 10z"),
            fill = SolidColor(Color.Black),
        )
    }
}

internal val filledFlashOn: ImageVector by lazy {
    materialIcon(name = "FlashOn", autoMirror = false) {
        addPath(pathData = pathNodes("M7 2v11h3v9l7-12h-4l4-8z"), fill = SolidColor(Color.Black))
    }
}

internal val filledFlipCameraAndroid: ImageVector by lazy {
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

internal val filledHistory: ImageVector by lazy {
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

internal val filledHome: ImageVector by lazy {
    materialIcon(name = "Home", autoMirror = false) {
        addPath(pathData = pathNodes("M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z"), fill = SolidColor(Color.Black))
    }
}

internal val filledInfo: ImageVector by lazy {
    materialIcon(name = "Info", autoMirror = false) {
        addPath(
            pathData = pathNodes("M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z"),
            fill = SolidColor(Color.Black),
        )
    }
}

internal val filledInventory: ImageVector by lazy {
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

internal val filledInventory2: ImageVector by lazy {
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

internal val filledKey: ImageVector by lazy {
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

internal val filledKeyboard: ImageVector by lazy {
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

internal val filledKeyboardReturn: ImageVector by lazy {
    materialIcon(name = "KeyboardReturn", autoMirror = false) {
        addPath(pathData = pathNodes("M19 7v4H5.83l3.58-3.59L8 6l-6 6 6 6 1.41-1.41L5.83 13H21V7z"), fill = SolidColor(Color.Black))
    }
}

internal val filledLan: ImageVector by lazy {
    materialIcon(name = "Lan", autoMirror = false) {
        addPath(pathData = pathNodes("M13 22h8v-7h-3v-4h-5V9h3V2H8v7h3v2H6v4H3v7h8v-7H8v-2h8v2h-3z"), fill = SolidColor(Color.Black))
    }
}

internal val filledLightMode: ImageVector by lazy {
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

internal val filledLocalAtm: ImageVector by lazy {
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

internal val filledLocalShipping: ImageVector by lazy {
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

internal val filledLocationOn: ImageVector by lazy {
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

internal val filledLock: ImageVector by lazy {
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

internal val filledLockClock: ImageVector by lazy {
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

internal val filledMenu: ImageVector by lazy {
    materialIcon(name = "Menu", autoMirror = false) {
        addPath(pathData = pathNodes("M3 18h18v-2H3v2zm0-5h18v-2H3v2zm0-7v2h18V6H3z"), fill = SolidColor(Color.Black))
    }
}

internal val filledNetworkCheck: ImageVector by lazy {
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

internal val filledNotifications: ImageVector by lazy {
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

internal val filledNotificationsActive: ImageVector by lazy {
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

internal val filledPaid: ImageVector by lazy {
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

internal val filledPauseCircle: ImageVector by lazy {
    materialIcon(name = "PauseCircle", autoMirror = false) {
        addPath(
            pathData = pathNodes("M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-1 14H9V8h2v8zm4 0h-2V8h2v8z"),
            fill = SolidColor(Color.Black),
        )
    }
}

internal val filledPayment: ImageVector by lazy {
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

internal val filledPayments: ImageVector by lazy {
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

internal val filledPeople: ImageVector by lazy {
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

internal val filledPerson: ImageVector by lazy {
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

internal val filledPersonAdd: ImageVector by lazy {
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

internal val filledPersonSearch: ImageVector by lazy {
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

internal val filledPhone: ImageVector by lazy {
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
