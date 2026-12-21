package com.moamen.pos.ui.screens.inventory

import android.content.Context
import com.moamen.pos.R
import com.moamen.pos.data.model.CountApproval
import com.moamen.pos.ui.viewmodel.CountEvent
import com.moamen.pos.util.Qty

/** نص الحدث للمستخدم (من strings.xml). null = لا رسالة. */
internal fun stockCountMessage(
    context: Context,
    event: CountEvent,
): String? =
    when (event) {
        is CountEvent.Scanned -> context.getString(R.string.sc_msg_scanned, event.item.name, Qty.format(event.total, event.item.unit))
        CountEvent.NotFound -> context.getString(R.string.sc_msg_not_found)
        CountEvent.Denied -> context.getString(R.string.sc_msg_denied)
        is CountEvent.Approved -> context.getString(R.string.sc_msg_approved, event.adjusted)
        is CountEvent.AllAdded -> context.getString(R.string.sc_msg_all_added, event.count)
        is CountEvent.Blocked -> blockedMessage(context, event.reason)
    }

private fun blockedMessage(
    context: Context,
    reason: CountApproval,
): String? {
    val separator = context.getString(R.string.sc_names_separator)
    return when (reason) {
        is CountApproval.Approved -> null
        CountApproval.NotDraft -> context.getString(R.string.sc_msg_not_draft)
        CountApproval.NothingCounted -> context.getString(R.string.sc_msg_nothing_counted)
        is CountApproval.ItemsMissing -> context.getString(R.string.sc_msg_items_missing, reason.items.joinToString(separator))
        is CountApproval.NewerCountExists -> context.getString(R.string.sc_msg_newer, reason.items.joinToString(separator))
    }
}
