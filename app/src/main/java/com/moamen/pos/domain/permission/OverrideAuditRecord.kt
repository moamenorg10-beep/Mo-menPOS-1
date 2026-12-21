package com.moamen.pos.domain.permission

/**
 * ما يُكتب في `audit_log` عن تجاوز مدير: من طلب (عمود `userId` في السجل) ومن وافق وأي عمليات ولماذا. الصيغة نصية
 * ثابتة (`المفتاح=القيمة` سطراً سطراً، والسبب آخراً) كي يقرأها «تقرير التجاوزات» في المرحلة 6 بلا تخمين.
 */
data class OverrideAuditRecord(
    val actions: Set<ActionPermission>,
    val approverId: Long,
    val scope: Long?,
    val reason: String,
    /** لمحاولة مرفوضة: سبب الرفض (`INVALID_CREDENTIALS` وغيرها). فارغ للموافقة. */
    val denial: String = "",
) {
    fun encode(): String =
        buildString {
            append("$KEY_ACTIONS=").append(ActionPermissions.serialize(actions)).append('\n')
            append("$KEY_APPROVER=").append(approverId).append('\n')
            if (scope != null) append("$KEY_SCOPE=").append(scope).append('\n')
            if (denial.isNotEmpty()) append("$KEY_DENIAL=").append(denial).append('\n')
            append("$KEY_REASON=").append(reason.replace('\n', ' ').replace('\r', ' ').trim())
        }

    companion object {
        private const val KEY_ACTIONS = "actions"
        private const val KEY_APPROVER = "approver"
        private const val KEY_SCOPE = "scope"
        private const val KEY_DENIAL = "denial"
        private const val KEY_REASON = "reason"

        /** عكس [encode]. null إن لم يكن النص بهذه الصيغة (صف تدقيق من نوع آخر أو تالف). */
        fun decode(details: String): OverrideAuditRecord? {
            val lines = details.split('\n')
            val values = HashMap<String, String>()
            for (line in lines) {
                val at = line.indexOf('=')
                if (at <= 0) continue
                values.putIfAbsent(line.substring(0, at), line.substring(at + 1))
            }
            val approver = values[KEY_APPROVER]?.toLongOrNull()
            val actions = ActionPermissions.parse(values[KEY_ACTIONS])
            if (approver == null || actions == null) return null
            return OverrideAuditRecord(
                actions = actions,
                approverId = approver,
                scope = values[KEY_SCOPE]?.toLongOrNull(),
                reason = values[KEY_REASON].orEmpty(),
                denial = values[KEY_DENIAL].orEmpty(),
            )
        }
    }
}
