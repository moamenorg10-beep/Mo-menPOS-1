package com.moamen.pos.ui.screens.shifts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.moamen.pos.data.model.Shift

/**
 * حالة شاشة الورديات: التبويب المختار، وحالات ظهور الحوارات، والوردية المحددة للحذف.
 * تُنشأ مرة في ShiftManagementScreen وتُمرَّر إلى الحوارات كما هي، فتبقى القراءة والكتابة على الحقول نفسها.
 */
class ShiftManagementScreenState {
    var selectedTab by mutableIntStateOf(0)
    var showStartShiftDialog by mutableStateOf(false)
    var showCloseShiftDialog by mutableStateOf(false)
    var showSwitchCashierDialog by mutableStateOf(false)
    var viewingZReportText by mutableStateOf<String?>(null)

    /** الوردية ونوع التقرير المعروض (X أو Z)، عشان زر الطباعة يرسم نفس التقرير كصورة. */
    var viewingReportShift by mutableStateOf<Shift?>(null)
    var viewingReportIsX by mutableStateOf(false)
    var shiftToDelete by mutableStateOf<Shift?>(null)

    fun showReport(
        text: String,
        shift: Shift,
        isX: Boolean,
    ) {
        viewingZReportText = text
        viewingReportShift = shift
        viewingReportIsX = isX
    }

    fun dismissReport() {
        viewingZReportText = null
        viewingReportShift = null
        viewingReportIsX = false
    }

    /** إغلاق وردية مستني تأكيد المستخدم بسبب طلبات مفتوحة: (النقدية الفعلية، ملاحظات الإغلاق). */
    var pendingClose by mutableStateOf<Pair<Double, String>?>(null)
}
