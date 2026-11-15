// Material Design icons used by this app, copied from Google's Material Design Icons (Apache-2.0).
// Replaces androidx.compose.material:material-icons-extended. Generated from SVG path data;
// do not edit by hand. Icons are declared on Icons.Filled and Icons.AutoMirrored.Filled, so
// call sites such as Icons.Default.Add keep working after an import change.

package com.moamen.pos.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

internal fun pathNodes(pathData: String) = PathParser().parsePathString(pathData).toNodes()

internal fun materialIcon(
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
