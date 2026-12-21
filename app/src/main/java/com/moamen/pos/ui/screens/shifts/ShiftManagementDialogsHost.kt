package com.moamen.pos.ui.screens.shifts

import android.content.Intent
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.ShiftLiveStats
import com.moamen.pos.data.model.User
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.shift.OpenOrdersSummary
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.invoiceNumberLtr
import org.koin.androidx.compose.koinViewModel

/**
 * حوارات شاشة الورديات: بدء وردية، وتقفيل الوردية، وتبديل الكاشير، ومعاينة Z، وتأكيد الحذف.
 * تُعرض حسب حالة ShiftManagementScreenState، وترتيب ظهورها كما كان داخل الشاشة الأصلية.
 */
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // خيارات/تبعيات بقيم افتراضية، واجهة أو كتلة واحدة متسلسلة
@Composable
fun ShiftManagementDialogsHost(
    viewModel: PosViewModel,
    uiState: ShiftManagementScreenState,
    appSettings: AppSettings,
    activeShift: Shift?,
    liveStats: ShiftLiveStats?,
    activeUsers: List<User>,
    allUsers: List<User>,
) {
    val context = LocalContext.current
    val shiftsViewModel: ShiftsViewModel = koinViewModel()

    // --- نافذة بدء وردية جديدة ---
    if (uiState.showStartShiftDialog) {
        StartShiftDialog(
            defaultCashier = appSettings.currentCashierName,
            currencySymbol = appSettings.currencySymbol,
            requireOpeningCash = appSettings.requireOpeningCash,
            onDismiss = { uiState.showStartShiftDialog = false },
            onConfirm = { openingCash, cashier, notes ->
                shiftsViewModel.startShift(openingCash, cashier, notes) { created, error ->
                    if (created != null) {
                        Toast
                            .makeText(
                                context,
                                "تم فتح الوردية رقم ${invoiceNumberLtr(created.shiftNumber)} بنجاح!",
                                Toast.LENGTH_LONG,
                            ).show()
                        uiState.showStartShiftDialog = false
                    } else if (error != null) {
                        Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                    }
                }
            },
        )
    }

    // --- نافذة تقفيل الوردية واعتماد Z-Report ---
    val shiftForClose = activeShift
    val heldInvoices by viewModel.heldInvoicesWithDetails.collectAsStateWithLifecycle()
    val openOrders = OpenOrdersSummary.of(heldInvoices.map { it.heldInvoice.tableNumber })
    val closeActiveShift = { actualCash: Double, closingNotes: String ->
        shiftForClose?.let { shift ->
            shiftsViewModel.closeShift(shift, actualCash, closingNotes) { closed, zReportReceipt, error ->
                if (closed != null) {
                    uiState.showCloseShiftDialog = false
                    uiState.showReport(zReportReceipt.orEmpty(), closed, isX = false)
                    Toast.makeText(context, "تم إغلاق وتقفيل الوردية واعتماد تقرير Z بنجاح!", Toast.LENGTH_LONG).show()
                } else if (error != null) {
                    Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    if (uiState.showCloseShiftDialog && shiftForClose != null && liveStats != null) {
        CloseShiftDialog(
            shift = shiftForClose,
            stats = liveStats,
            currencySymbol = appSettings.currencySymbol,
            onDismiss = { uiState.showCloseShiftDialog = false },
            onConfirm = { actualCash, closingNotes ->
                // طلبات مفتوحة لسه ما اتدفعتش: تنبيه وتأكيد قبل القفل (مش منع)
                if (viewModel.features.isVisible(FeatureId.TABLE_NUMBERS, appSettings) && openOrders.hasOpenOrders) {
                    uiState.pendingClose = actualCash to closingNotes
                } else {
                    closeActiveShift(actualCash, closingNotes)
                }
            },
        )
    }

    uiState.pendingClose?.let { (actualCash, closingNotes) ->
        OpenOrdersCloseWarning(
            summary = openOrders,
            onConfirm = {
                uiState.pendingClose = null
                closeActiveShift(actualCash, closingNotes)
            },
            onDismiss = { uiState.pendingClose = null },
        )
    }

    // --- نافذة تبديل الكاشير / المستخدم السريع ---
    if (uiState.showSwitchCashierDialog) {
        SwitchCashierDialog(
            currentName = appSettings.currentCashierName,
            registeredUsers = if (activeUsers.isNotEmpty()) activeUsers else allUsers,
            onDismiss = { uiState.showSwitchCashierDialog = false },
            onSelect = { newName ->
                shiftsViewModel.updateCurrentCashierName(newName)
                Toast
                    .makeText(
                        context,
                        context.getString(R.string.shifts_shift_management_2, newName.toString()),
                        Toast.LENGTH_SHORT,
                    ).show()
                uiState.showSwitchCashierDialog = false
            },
        )
    }

    // --- نافذة عرض وطباعة تقرير Z / X بصيغة الإيصال الحراري ---
    uiState.viewingZReportText?.let { reportText ->
        ZReportPreviewDialog(
            reportText = reportText,
            onDismiss = { uiState.dismissReport() },
            onPrint = {
                // بيطبع التقرير المعروض نفسه كصورة (X أو Z)، مش فاتورة تجريبية
                uiState.viewingReportShift?.let { shift ->
                    shiftsViewModel.printShiftReport(shift, uiState.viewingReportIsX) { _, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }
            },
            onShare = {
                val intent =
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.shifts_shift_management_1))
                        putExtra(Intent.EXTRA_TEXT, reportText)
                    }
                context.startActivity(Intent.createChooser(intent, context.getString(R.string.shifts_shift_management_4)))
            },
        )
    }

    // --- تأكيد حذف وردية من السجل ---
    uiState.shiftToDelete?.let { shift ->
        AlertDialog(
            onDismissRequest = { uiState.shiftToDelete = null },
            title = { Text(stringResource(R.string.shifts_shift_management_3), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    stringResource(
                        R.string.shifts_shift_management_6,
                        invoiceNumberLtr(shift.shiftNumber).toString(),
                        shift.cashierName.toString(),
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        shiftsViewModel.deleteShift(shift.id) { deleted, message ->
                            Toast
                                .makeText(
                                    context,
                                    if (deleted) "تم حذف الوردية بنجاح" else message,
                                    Toast.LENGTH_LONG,
                                ).show()
                        }
                        uiState.shiftToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                ) {
                    Text(stringResource(R.string.shifts_shift_management_5), color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { uiState.shiftToDelete = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}
