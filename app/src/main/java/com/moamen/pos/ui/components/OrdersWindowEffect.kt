package com.moamen.pos.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppDateFormatter

/**
 * يطلب من [PosViewModel] تحميل الطلبات من [fromMillis] فصاعداً (0 = كل التاريخ، null = لا حاجة لأكثر من النافذة
 * الافتراضية) ما دامت الشاشة ظاهرة، ويسحب الطلب عند انصرافها فتعود الذاكرة للحجم الافتراضي (المرحلة 4.1).
 * [owner] اسم ثابت للشاشة حتى لا يلغي انصراف شاشة طلب شاشة أخرى مفتوحة.
 */
@Suppress("FunctionNaming") // اصطلاح Compose: أسماء الـ Composable بحرف كبير
@Composable
fun OrdersWindowEffect(
    viewModel: PosViewModel,
    owner: String,
    fromMillis: Long?,
) {
    LaunchedEffect(owner, fromMillis) { viewModel.ordersWindow.request(owner, fromMillis) }
    DisposableEffect(owner) { onDispose { viewModel.ordersWindow.request(owner, null) } }
}

/**
 * نافذة الطلبات لفلتر تاريخ شاشة الطلبات: الوردية الحالية تكفيها النافذة الافتراضية (ما لم تكن أقدم منها)،
 * وأي نطاق آخر يبدأ من تاريخ «من» (فارغ أو غير مقروء = كل التاريخ، فيبقى سلوك الفلتر كما كان).
 */
@Suppress("FunctionNaming") // اصطلاح Compose: أسماء الـ Composable بحرف كبير
@Composable
fun OrdersFilterWindowEffect(
    viewModel: PosViewModel,
    isCurrentShiftFilter: Boolean,
    fromDateStr: String,
    dateFormatter: AppDateFormatter,
) {
    val activeShift by viewModel.activeShift.collectAsStateWithLifecycle()
    val allShifts by viewModel.allShifts.collectAsStateWithLifecycle()
    val fromMillis =
        remember(isCurrentShiftFilter, fromDateStr, activeShift, allShifts) {
            when {
                isCurrentShiftFilter -> (activeShift ?: allShifts.maxByOrNull { it.id })?.startTime
                fromDateStr.isBlank() -> 0L
                else -> dateFormatter.parseStartOfDayMillis(fromDateStr) ?: 0L
            }
        }
    OrdersWindowEffect(viewModel, "orders_screen", fromMillis)
}
