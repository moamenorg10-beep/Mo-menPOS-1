package com.moamen.pos.util

import com.moamen.pos.data.model.OrderType

/**
 * Helpers for mixing left-to-right tokens (invoice numbers such as `ORD-261026-032153-779`,
 * dates, phone numbers) inside right-to-left Arabic sentences.
 *
 * Without an explicit direction the bidi algorithm reorders the neutral characters around such
 * tokens (`#`, `-`, `/`, `:` ...), which produces garbled text like `ORD-261026-032153-779#` or
 * `03:21 2026/10/26`. Wrapping the token in an LTR embedding keeps it as one intact unit.
 *
 * LRE/PDF are used (not the newer isolates) because they render correctly on every API level
 * from the app's minSdk (24) upwards.
 */
private const val LRE = '‪' // LEFT-TO-RIGHT EMBEDDING
private const val PDF = '‬' // POP DIRECTIONAL FORMATTING

/** Returns this text wrapped so it is always laid out left-to-right as a single unit. */
fun String.asLtr(): String = if (isEmpty()) this else "$LRE$this$PDF"

/** Formats an invoice number as an intact LTR token with a leading `#`, e.g. `#ORD-261026-032153-779`. */
fun invoiceNumberLtr(number: String): String = "#$number".asLtr()

/** Arabic label for an order type code (`DINE_IN`, `TAKEAWAY`, `DELIVERY`). Unknown codes are returned as-is. */
fun orderTypeLabelAr(type: String): String =
    when (type) {
        OrderType.DINE_IN -> "صالة"
        OrderType.TAKEAWAY -> "سفري"
        OrderType.DELIVERY -> "توصيل"
        else -> type
    }
