package com.moamen.pos.util

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.KitchenItemStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.newRowUuid
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** سطر في مسودة السلة: معرّفات بس (المنتج بيتقرا من القاعدة وقت الاسترجاع)، و[productName] للتأكد إنه نفس المنتج. */
data class CartDraftLine(
    val productId: Long,
    val productName: String,
    val quantity: Long,
    val discountType: String,
    val discountValue: Double,
    val note: String,
    val addonIds: List<Long>,
    val variantId: Long?,
    val kitchenBatch: Int,
    val kitchenStatus: String,
    val kitchenSentAt: Long?,
    val kitchenReadyAt: Long?,
    val kitchenCancelledAt: Long?,
    val manualUnitPrice: Long? = null,
    /** فاضي في المسودات القديمة: السطر بياخد هوية جديدة وقت الاسترجاع. */
    val lineId: String = "",
)

/**
 * مسودة السلة الحالية (الطلب اللي لسه ما اتدفعش ولا اتعلّق)، بتتحفظ على الجهاز علشان ما تضيعش لو التطبيق اتقفل
 * أو الموبايل فصل شحن (خصوصاً بعد الإرسال للمطبخ).
 */
data class CartDraft(
    val lines: List<CartDraftLine>,
    val orderType: String,
    val deliveryFee: Long,
    val discountType: String,
    val discountValue: Double,
    val redeemedPoints: Int,
    val customerId: Long?,
    val customerPhone: String,
    val customerAddress: String,
    val tableNumber: String?,
    val prepSecondsOverride: Int?,
    val savedAt: Long,
    val wholesale: Boolean = false,
)

/** التحويل بين السلة والمسودة وJSON (نقي، من غير ملفات). */
object CartDrafts {
    private const val VERSION = 1

    fun lineOf(item: CartItem): CartDraftLine =
        CartDraftLine(
            productId = item.product.id,
            productName = item.product.name,
            quantity = item.quantity,
            discountType = item.itemDiscountType,
            discountValue = item.itemDiscountValue,
            note = item.itemNote,
            addonIds = item.selectedAddons.map { it.id },
            variantId = item.variant?.id,
            kitchenBatch = item.kitchenBatch,
            kitchenStatus = item.kitchenStatus,
            kitchenSentAt = item.kitchenSentAt,
            kitchenReadyAt = item.kitchenReadyAt,
            kitchenCancelledAt = item.kitchenCancelledAt,
            manualUnitPrice = item.manualUnitPrice,
            lineId = item.lineId,
        )

    /**
     * بيرجّع السطور كـ[CartItem]. السطر اللي منتجه اتمسح أو اتغيّر اسمه (بعد استعادة نسخة احتياطية مثلاً) بيتشال بدل
     * ما يتربط بمنتج غلط، وكذلك السطر اللي حجمه اتمسح. الكمية الصفر أو السالبة بتتشال. [variants] مفتاحها معرّف الحجم.
     */
    fun toCartItems(
        draft: CartDraft,
        products: List<Product>,
        addons: List<ProductAddon>,
        variants: Map<Long, ProductVariant>,
    ): List<CartItem> {
        val byId = products.associateBy { it.id }
        return draft.lines.mapNotNull { line ->
            val product = byId[line.productId]?.takeIf { it.name == line.productName }
            if (product == null || line.quantity <= 0L) return@mapNotNull null
            // الحجم اتمسح: السطر بيتشال بدل ما يرجع بسعر المنتج الأساسي
            if (line.variantId != null && variants[line.variantId] == null) return@mapNotNull null
            val ids = line.addonIds.toSet()
            CartItem(
                product = product,
                quantity = line.quantity,
                itemDiscountType = if (line.discountType in DiscountType.ALL) line.discountType else DiscountType.NONE,
                itemDiscountValue = line.discountValue.takeIf { it.isFinite() } ?: 0.0,
                itemNote = line.note,
                manualUnitPrice = line.manualUnitPrice?.takeIf { it >= 0L && product.priceChangeAllowed },
                selectedAddons = addons.filter { it.id in ids },
                variant = line.variantId?.let { variants[it] },
                kitchenBatch = line.kitchenBatch.coerceAtLeast(0),
                kitchenStatus = KitchenItemStatus.normalize(line.kitchenStatus),
                kitchenSentAt = line.kitchenSentAt,
                kitchenReadyAt = line.kitchenReadyAt,
                kitchenCancelledAt = line.kitchenCancelledAt,
                lineId = line.lineId.ifBlank { newRowUuid() },
            )
        }
    }

    fun encode(draft: CartDraft): String {
        val lines = JSONArray()
        for (l in draft.lines) {
            lines.put(
                JSONObject()
                    .put("productId", l.productId)
                    .put("productName", l.productName)
                    .put("quantity", l.quantity)
                    .put("discountType", l.discountType)
                    .put("discountValue", finite(l.discountValue))
                    .put("note", l.note)
                    .put("addonIds", JSONArray(l.addonIds))
                    .putOpt("variantId", l.variantId)
                    .put("kitchenBatch", l.kitchenBatch)
                    .put("kitchenStatus", l.kitchenStatus)
                    .putOpt("kitchenSentAt", l.kitchenSentAt)
                    .putOpt("kitchenReadyAt", l.kitchenReadyAt)
                    .putOpt("kitchenCancelledAt", l.kitchenCancelledAt)
                    .putOpt("manualUnitPrice", l.manualUnitPrice)
                    .put("lineId", l.lineId),
            )
        }
        return JSONObject()
            .put("v", VERSION)
            .put("lines", lines)
            .put("orderType", draft.orderType)
            .put("deliveryFee", draft.deliveryFee)
            .put("discountType", draft.discountType)
            .put("discountValue", finite(draft.discountValue))
            .put("redeemedPoints", draft.redeemedPoints)
            .putOpt("customerId", draft.customerId)
            .put("customerPhone", draft.customerPhone)
            .put("customerAddress", draft.customerAddress)
            .putOpt("tableNumber", draft.tableNumber)
            .putOpt("prepSecondsOverride", draft.prepSecondsOverride)
            .put("savedAt", draft.savedAt)
            .put("wholesale", draft.wholesale)
            .toString()
    }

    /** null لو النص تالف أو من نسخة مش معروفة أو مفيش فيه أسطر (ما بتفشلش). */
    fun decode(json: String?): CartDraft? {
        if (json.isNullOrBlank()) return null
        return try {
            val o = JSONObject(json)
            if (o.optInt("v", 0) != VERSION) return null
            val array = o.optJSONArray("lines") ?: return null
            val lines = (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(::decodeLine) }
            if (lines.isEmpty()) return null
            val orderType = o.optString("orderType", OrderType.DINE_IN)
            val discountType = o.optString("discountType", DiscountType.NONE)
            CartDraft(
                lines = lines,
                orderType = if (orderType in OrderType.ALL) orderType else OrderType.DINE_IN,
                deliveryFee = o.optLong("deliveryFee", 0L).coerceAtLeast(0L),
                discountType = if (discountType in DiscountType.ALL) discountType else DiscountType.NONE,
                discountValue = o.optDouble("discountValue", 0.0).takeIf { it.isFinite() } ?: 0.0,
                redeemedPoints = o.optInt("redeemedPoints", 0).coerceAtLeast(0),
                customerId = optLong(o, "customerId"),
                customerPhone = o.optString("customerPhone", ""),
                customerAddress = o.optString("customerAddress", ""),
                tableNumber = o.optString("tableNumber", "").ifBlank { null },
                prepSecondsOverride = optLong(o, "prepSecondsOverride")?.toInt()?.takeIf { it >= 0 },
                savedAt = o.optLong("savedAt", 0L),
                wholesale = o.optBoolean("wholesale", false),
            )
        } catch (_: JSONException) {
            null
        }
    }

    private fun decodeLine(o: JSONObject): CartDraftLine? {
        val productId = optLong(o, "productId") ?: return null
        val ids = o.optJSONArray("addonIds")
        return CartDraftLine(
            productId = productId,
            productName = o.optString("productName", ""),
            quantity = o.optLong("quantity", 0L),
            discountType = o.optString("discountType", DiscountType.NONE),
            discountValue = o.optDouble("discountValue", 0.0),
            note = o.optString("note", ""),
            addonIds = if (ids == null) emptyList() else (0 until ids.length()).map { ids.optLong(it) },
            variantId = optLong(o, "variantId"),
            kitchenBatch = o.optInt("kitchenBatch", 0),
            kitchenStatus = o.optString("kitchenStatus", KitchenItemStatus.NEW),
            kitchenSentAt = optLong(o, "kitchenSentAt"),
            kitchenReadyAt = optLong(o, "kitchenReadyAt"),
            kitchenCancelledAt = optLong(o, "kitchenCancelledAt"),
            manualUnitPrice = optLong(o, "manualUnitPrice"),
            lineId = o.optString("lineId", ""),
        )
    }

    private fun optLong(
        o: JSONObject,
        key: String,
    ): Long? = if (o.has(key) && !o.isNull(key)) o.optLong(key) else null

    private fun finite(value: Double): Double = if (value.isFinite()) value else 0.0
}
