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
    var shiftToDelete by mutableStateOf<Shift?>(null)

    /** إغلاق وردية مستني تأكيد المستخدم بسبب طلبات مفتوحة: (النقدية الفعلية، ملاحظات الإغلاق). */
    var pendingClose by mutableStateOf<Pair<Double, String>?>(null)
}
