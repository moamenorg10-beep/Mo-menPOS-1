package com.moamen.pos.ui.viewmodel

import android.database.sqlite.SQLiteException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.repository.KitchenDisplayRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.kitchen.KitchenCartMeta
import com.moamen.pos.domain.kitchen.KitchenCartStatus
import com.moamen.pos.domain.kitchen.KitchenDisplayRules
import com.moamen.pos.domain.kitchen.KitchenLine
import com.moamen.pos.domain.kitchen.KitchenTicket
import com.moamen.pos.domain.kitchen.KitchenTicketSource
import com.moamen.pos.domain.kitchen.KitchenTickets
import com.moamen.pos.util.AppLog
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "KitchenDisplayVM"
private const val STOP_TIMEOUT_MILLIS = 5_000L
private const val CLOCK_TICK_MILLIS = 1_000L

/** الطلبات المدفوعة اللي بتظهر على شاشة التحضير: اللي اتبعتت أصنافها في آخر 24 ساعة. */
private const val ACTIVE_ORDERS_WINDOW_MILLIS = 24L * 60L * 60L * 1000L

/**
 * شاشة التحضير (خطة الطاولات، المرحلة 6). بتجمّع طلبات المطبخ من التلات مصادر: السلة الحالية (في الذاكرة)،
 * والفواتير المعلّقة، والطلبات المدفوعة. القراءة من قاعدة البيانات بتتراقب مع جدول البنود، فأي تغيير حالة بيظهر فوراً.
 * تغيير الحالة بيروح للمصدر الصح، ولو الطلب كله جهز بيتبعت تنبيه لـ[KitchenReadyNotifier].
 */
class KitchenDisplayViewModel(
    private val repository: PosRepository,
    private val kitchenRepository: KitchenDisplayRepository,
    private val cartState: CartState,
    private val notifier: KitchenReadyNotifier,
    private val settingsState: SettingsState,
) : ViewModel() {
    // اسم العميل النقدي العام: بيتشال من عرض الطلب (الاسم الحقيقي بس هو اللي بيظهر)
    private val defaultCustomerName = Order(orderNumber = "").customerName

    /** الساعة (بالميلي ثانية)، بتتحدّث كل ثانية طول ما الشاشة مفتوحة، علشان العدّادات تمشي. */
    val now: StateFlow<Long> =
        flow {
            while (true) {
                emit(System.currentTimeMillis())
                delay(CLOCK_TICK_MILLIS)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), System.currentTimeMillis())

    /** كل طلبات المطبخ (مفتوحة وجاهزة)، والتقسيم لتبويبات بيتم في [KitchenQueue]. null = لسه بيتحمّل أول مرة. */
    val tickets: StateFlow<List<KitchenTicket>?> =
        combine(cartTicket(), heldTickets(), orderTickets()) { cart, held, orders ->
            listOfNotNull(cart) + held + orders
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /** التنبيهات الصوتية مفعّلة في الإعدادات (`enableSoundEffects`). */
    fun isSoundEnabled(): Boolean = settingsState.appSettings.value.enableSoundEffects

    /** يغيّر حالة سطر واحد (جديد، قيد التحضير، جاهز). */
    fun setLineStatus(
        ticket: KitchenTicket,
        line: KitchenLine,
        status: String,
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val ref = line.ref
            val id = ticket.key.id
            runUpdate {
                when (ticket.key.source) {
                    KitchenTicketSource.CART -> {
                        cartState.cart.update { cart -> KitchenCartStatus.setStatus(cart, ref, status, now) ?: cart }
                    }

                    KitchenTicketSource.HELD -> kitchenRepository.setHeldItemStatus(id, ref, status)

                    KitchenTicketSource.ORDER -> kitchenRepository.setOrderItemStatus(id, ref, status)
                }
            }
            announceIfNowReady(ticket, KitchenDisplayRules.withStatus(ticket, ref, status, now))
        }
    }

    /** يعلّم كل الأصناف المفتوحة في الطلب جاهزة. */
    fun markAllReady(ticket: KitchenTicket) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val id = ticket.key.id
            runUpdate {
                when (ticket.key.source) {
                    KitchenTicketSource.CART -> cartState.cart.update { KitchenCartStatus.setAllReady(it, now) }
                    KitchenTicketSource.HELD -> kitchenRepository.markAllHeldItemsReady(id)
                    KitchenTicketSource.ORDER -> kitchenRepository.markAllOrderItemsReady(id)
                }
            }
            announceIfNowReady(ticket, KitchenDisplayRules.withAllReady(ticket, now))
        }
    }

    /** يحفظ تعديل الشيف لوقت الطلب بالثواني، أو null لإرجاعه لحساب أطول صنف. */
    fun setPrepOverride(
        ticket: KitchenTicket,
        seconds: Int?,
    ) {
        viewModelScope.launch {
            val id = ticket.key.id
            runUpdate {
                when (ticket.key.source) {
                    KitchenTicketSource.CART -> cartState.prepSecondsOverride.value = seconds
                    KitchenTicketSource.HELD -> kitchenRepository.setHeldPrepOverride(id, seconds)
                    KitchenTicketSource.ORDER -> kitchenRepository.setOrderPrepOverride(id, seconds)
                }
            }
        }
    }

    private suspend fun runUpdate(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: SQLiteException) {
            AppLog.e(TAG, "Kitchen display update failed", e)
        }
    }

    private fun announceIfNowReady(
        before: KitchenTicket,
        after: KitchenTicket,
    ) {
        if (!KitchenDisplayRules.isFullyReady(before) && KitchenDisplayRules.isFullyReady(after)) notifier.announce(after)
    }

    private fun prepSecondsMap(products: List<Product>): Map<Long, Int?> = products.associate { it.id to it.prepTimeSeconds }

    private fun cartTicket(): Flow<KitchenTicket?> =
        combine(cartMeta(), cartState.cart, repository.allProducts) { meta, cart, products ->
            val prep = prepSecondsMap(products)
            KitchenTickets.fromCart(cart, meta) { prep[it] }
        }

    private fun cartMeta(): Flow<KitchenCartMeta> =
        combine(
            cartState.orderType,
            cartState.tableNumber,
            cartState.selectedCustomer,
            cartState.prepSecondsOverride,
        ) { type, table, customer, prepOverride ->
            KitchenCartMeta(type, table, customer?.name?.takeIf { it != defaultCustomerName }, prepOverride)
        }

    private fun heldTickets(): Flow<List<KitchenTicket>> =
        combine(
            kitchenRepository.observeHeldWithSentItems(),
            repository.allProducts,
            repository.allProductAddons,
        ) { held, products, addons ->
            val prep = prepSecondsMap(products)
            buildHeldInvoicesWithDetails(repository, held, products, addons)
                .mapNotNull { KitchenTickets.fromHeld(it, defaultCustomerName) { id -> prep[id] } }
        }

    private fun orderTickets(): Flow<List<KitchenTicket>> =
        flow {
            val since = System.currentTimeMillis() - ACTIVE_ORDERS_WINDOW_MILLIS
            emitAll(
                combine(kitchenRepository.observeOrdersWithSentItems(since), repository.allProducts) { orders, products ->
                    val prep = prepSecondsMap(products)
                    val items = kitchenRepository.getKitchenOrderItems(orders.map { it.id }).groupBy { it.orderId }
                    orders.mapNotNull { order ->
                        KitchenTickets.fromOrder(order, items[order.id].orEmpty(), defaultCustomerName) { id -> prep[id] }
                    }
                },
            )
        }
}
