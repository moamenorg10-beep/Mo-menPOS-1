package com.moamen.pos.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.data.model.Order
import com.moamen.pos.ui.viewmodel.OrdersViewModel
import com.moamen.pos.util.AppDateFormatter
import org.koin.androidx.compose.koinViewModel

/**
 * يطلب من [OrdersViewModel] تحميل الطلبات من [fromMillis] فصاعداً (0 = كل التاريخ، null = لا حاجة لأكثر من النافذة
 * الافتراضية) ما دامت الشاشة ظاهرة، ويسحب الطلب عند انصرافها فتعود الذاكرة للحجم الافتراضي (المرحلة 4.1).
 * [owner] اسم ثابت للشاشة حتى لا يلغي انصراف شاشة طلب شاشة أخرى مفتوحة.
 */
@Suppress("FunctionNaming") // اصطلاح Compose: أسماء الـ Composable بحرف كبير
@Composable
fun OrdersWindowEffect(
    viewModel: OrdersViewModel,
    owner: String,
    fromMillis: Long?,
) {
    LaunchedEffect(owner, fromMillis) { viewModel.requestOrdersFrom(owner, fromMillis) }
    DisposableEffect(owner) { onDispose { viewModel.requestOrdersFrom(owner, null) } }
}

@Composable
fun rememberOrdersWindow(
    owner: String,
    fromMillis: Long?,
): State<List<Order>> {
    val viewModel: OrdersViewModel = koinViewModel()
    OrdersWindowEffect(viewModel, owner, fromMillis)
    return viewModel.orders.collectAsStateWithLifecycle()
}

/**
 * نافذة الطلبات لفلتر تاريخ شاشة الطلبات: الوردية الحالية تكفيها النافذة الافتراضية (ما لم تكن أقدم منها)،
 * وأي نطاق آخر يبدأ من تاريخ «من» (فارغ أو غير مقروء = كل التاريخ، فيبقى سلوك الفلتر كما كان).
 */
@Composable
fun rememberOrdersFilterWindow(
    isCurrentShiftFilter: Boolean,
    fromDateStr: String,
    dateFormatter: AppDateFormatter,
): State<List<Order>> {
    val ordersViewModel: OrdersViewModel = koinViewModel()
    val activeShift by ordersViewModel.activeShift.collectAsStateWithLifecycle()
    val allShifts by ordersViewModel.shifts.collectAsStateWithLifecycle()
    val fromMillis =
        remember(isCurrentShiftFilter, fromDateStr, activeShift, allShifts) {
            when {
                isCurrentShiftFilter -> (activeShift ?: allShifts.maxByOrNull { it.id })?.startTime
                fromDateStr.isBlank() -> 0L
                else -> dateFormatter.parseStartOfDayMillis(fromDateStr) ?: 0L
            }
        }
    OrdersWindowEffect(ordersViewModel, "orders_screen", fromMillis)
    return ordersViewModel.orders.collectAsStateWithLifecycle()
}
