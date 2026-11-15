package com.moamen.pos.ui.screens.sync

import com.moamen.pos.sync.JoinResult

/** مراحل نافذة الانضمام إلى المتجر. */
internal sealed class JoinUi {
    object Checking : JoinUi()

    object ConfirmCreate : JoinUi()

    data class ConfirmJoin(
        val storeId: String,
    ) : JoinUi()

    object Working : JoinUi()

    data class Message(
        val text: String,
    ) : JoinUi()
}

internal fun joinResultUi(result: JoinResult): JoinUi? =
    when (result) {
        is JoinResult.Joined -> {
            JoinUi.Message(
                if (result.createdStore) {
                    "أُنشئ المتجر وصار هذا الجهاز الأول فيه (رمز الجهاز ${result.deviceCode}). المزامنة مفعّلة."
                } else {
                    "انضم هذا الجهاز إلى المتجر (رمز الجهاز ${result.deviceCode}). المزامنة مفعّلة."
                },
            )
        }

        is JoinResult.Refused -> {
            JoinUi.Message("صيغة المتجر على Drive أحدث من هذا التطبيق أو يتطلب إصداراً أحدث. حدّث التطبيق.")
        }

        JoinResult.SnapshotNotYetVisible -> {
            JoinUi.Message("لقطة المتجر لم تظهر بعد على Drive. أعد المحاولة بعد قليل.")
        }

        is JoinResult.AlreadyInAnotherStore -> {
            JoinUi.Message("هذا الجهاز مرتبط بمتجر آخر. غادر متجره الحالي أولاً أو اختر حسابه.")
        }

        is JoinResult.Failed -> {
            JoinUi.Message(result.message)
        }
    }
