package com.moamen.pos.ui.components

/**
 * مفاتيح فريدة لعناصر القوائم الكسولة. لكل نوع كيان بادئة خاصة به حتى لا يتصادم
 * معرّف فاتورة رقم 1 مع مصروف رقم 1 داخل نفس LazyColumn.
 * لا تستخدم it.id مباشرة كمفتاح؛ أضف دالة هنا لأي كيان جديد.
 */
object LazyKeys {
    private fun key(
        type: String,
        id: Any,
    ): String = "$type:$id"

    fun order(id: Any) = key("order", id)

    fun orderItem(id: Any) = key("order_item", id)

    fun purchase(id: Any) = key("purchase", id)

    fun purchaseItem(id: Any) = key("purchase_item", id)

    fun expense(id: Any) = key("expense", id)

    fun returnTx(id: Any) = key("return", id)

    fun returnItem(id: Any) = key("return_item", id)

    fun shift(id: Any) = key("shift", id)

    fun user(id: Any) = key("user", id)

    fun heldInvoice(id: Any) = key("held_invoice", id)

    fun product(id: Any) = key("product", id)

    fun addon(id: Any) = key("addon", id)

    fun customer(id: Any) = key("customer", id)

    fun supplier(id: Any) = key("supplier", id)

    fun stockItem(id: Any) = key("stock_item", id)

    fun cashTx(id: Any) = key("cash_tx", id)
}
