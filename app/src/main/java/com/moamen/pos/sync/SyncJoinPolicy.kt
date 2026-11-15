package com.moamen.pos.sync

import org.json.JSONObject
import kotlin.math.abs

/*
 * قواعد الانضمام واللقطات والاستعادة (المرحلة 7) كدوال نقية بلا Android ولا Drive.
 * الكود الذي يقرأ الملفات ويكتب اللقطات ويعدّل قاعدة البيانات يستدعي هذه القواعد، ولا يقرر بنفسه.
 */

/** رقم صيغة المزامنة الذي يفهمه هذا الإصدار. متجر بصيغة أحدث يوقف المزامنة برسالة «حدّث التطبيق». */
const val SYNC_FORMAT_VERSION = 1

/** الفرق المقيس عند الانضمام الذي يُزاح به `hlc` المحلي، إن تجاوز هذا الحد (معدّل 4). */
const val CLOCK_SHIFT_THRESHOLD_MS = 2 * 60 * 1000L

/** لقطة كل 200 دفعة أو أسبوعياً، أيهما أقرب (معدّل). */
const val SNAPSHOT_EVERY_BATCHES = 200
const val SNAPSHOT_MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

/** ملف `store.json` في appDataFolder: هوية المتجر وصيغته وأدنى إصدار تطبيق يقرؤه. */
data class StoreDescriptor(
    val storeId: String,
    val formatVersion: Int,
    val minAppVersionCode: Int,
) {
    fun toJson(): String =
        JSONObject()
            .put("storeId", storeId)
            .put("formatVersion", formatVersion)
            .put("minAppVersionCode", minAppVersionCode)
            .toString()

    companion object {
        /** null إن كان الملف تالفاً أو ينقصه حقل أساسي. */
        fun fromJson(text: String): StoreDescriptor? =
            try {
                val json = JSONObject(text)
                val storeId = json.optString("storeId")
                if (storeId.isBlank()) {
                    null
                } else {
                    StoreDescriptor(storeId, json.getInt("formatVersion"), json.optInt("minAppVersionCode", 1))
                }
            } catch (_: org.json.JSONException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }

        /** إن ظهر أكثر من `store.json` (جهازان أنشآه معاً) يبقى الأقدم `createdTime`، والتساوي لأصغر المعرّف. */
        fun pickOldest(files: List<RemoteFileInfo>): RemoteFileInfo? = files.minWithOrNull(compareBy<RemoteFileInfo>({ it.createdTime }, { it.id }))
    }
}

sealed class StoreCompatibility {
    object Compatible : StoreCompatibility()

    /** صيغة المتجر أحدث مما يفهمه الجهاز: تتوقف المزامنة وتظهر رسالة «حدّث التطبيق». */
    object FormatTooNew : StoreCompatibility()

    /** أدنى إصدار تطبيق يطلبه المتجر أعلى من إصدار هذا التطبيق. */
    object AppTooOld : StoreCompatibility()
}

fun checkStoreCompatibility(
    store: StoreDescriptor,
    appVersionCode: Int,
): StoreCompatibility =
    when {
        store.formatVersion > SYNC_FORMAT_VERSION -> StoreCompatibility.FormatTooNew
        store.minAppVersionCode > appVersionCode -> StoreCompatibility.AppTooOld
        else -> StoreCompatibility.Compatible
    }

/** مطالبة رمز الفاتورة (`A`, `B`...) من جهاز: الملف `claim_<الرمز>_<deviceId>`. */
data class DeviceCodeClaim(
    val code: Char,
    val deviceId: String,
    val createdTime: Long,
)

sealed class ClaimDecision {
    /** الجهاز فاز بالرمز. */
    data class Won(
        val code: Char,
    ) : ClaimDecision()

    /** فاز جهاز آخر بالرمز؛ يجرب الجهاز الرمز التالي. */
    data class Lost(
        val code: Char,
        val winnerDeviceId: String,
    ) : ClaimDecision()

    /** مطالبة الجهاز نفسه لم تظهر بعد في القائمة (تأخر التناسق في Drive)؛ تُعاد القراءة لاحقاً. */
    object NotVisibleYet : ClaimDecision()
}

object DeviceCodeClaims {
    private val claimName = Regex("^claim_([A-Z])_(.+)$")

    fun fileName(
        code: Char,
        deviceId: String,
    ): String = "claim_${code}_$deviceId"

    /** null إن لم يكن الاسم مطالبة صالحة. */
    fun parse(
        fileName: String,
        createdTime: Long,
    ): DeviceCodeClaim? {
        val match = claimName.matchEntire(fileName) ?: return null
        return DeviceCodeClaim(match.groupValues[1][0], match.groupValues[2], createdTime)
    }

    /** الفائز: الأقدم `createdTime`، والتساوي لأصغر `deviceId`. الوقت يضعه خادم Drive لا ساعة الجهاز. */
    fun winner(claims: List<DeviceCodeClaim>): DeviceCodeClaim? = claims.minWithOrNull(compareBy<DeviceCodeClaim>({ it.createdTime }, { it.deviceId }))

    /** الرمز التالي بعد [code]، أو null إن نفدت الرموز. */
    fun nextCode(code: Char): Char? = if (code in 'A' until 'Z') code + 1 else null

    /**
     * يحكم على مطالبة [myDeviceId] للرمز [code] بناءً على القائمة التي قرأها الجهاز.
     * التناسق في Drive غير مضمون، فهذا تحسين يقلل التضارب، والضمان الفعلي قاعدة تعارض الأرقام.
     */
    fun decide(
        code: Char,
        myDeviceId: String,
        claimsForCode: List<DeviceCodeClaim>,
    ): ClaimDecision {
        val sameCode = claimsForCode.filter { it.code == code }
        if (sameCode.none { it.deviceId == myDeviceId }) return ClaimDecision.NotVisibleYet
        val winner = winner(sameCode) ?: return ClaimDecision.NotVisibleYet
        return if (winner.deviceId == myDeviceId) {
            ClaimDecision.Won(code)
        } else {
            ClaimDecision.Lost(code, winner.deviceId)
        }
    }
}

object SnapshotPolicy {
    /** اللقطة مستحقة إن تجاوزت الدفعات الحد، أو مرّ أسبوع على آخر لقطة، أيهما أقرب. */
    fun isDue(
        batchesSinceLastSnapshot: Int,
        lastSnapshotAgeMs: Long,
    ): Boolean = batchesSinceLastSnapshot >= SNAPSHOT_EVERY_BATCHES || lastSnapshotAgeMs >= SNAPSHOT_MAX_AGE_MS

    /**
     * الجهاز متأخر عن دفعات حُذفت من Drive: آخر دفعة طبّقها من جهاز مرسل أقل من (أقدم دفعة باقية − 1).
     * عندئذ لا يلحق بالدفعات، ويعيد التهيئة من أحدث لقطة. إن لم تبق دفعات فلا حكم.
     */
    fun mustRebuildFromSnapshot(
        lastBatchApplied: Long,
        oldestRemainingBatch: Long?,
    ): Boolean = oldestRemainingBatch != null && lastBatchApplied < oldestRemainingBatch - 1
}

object JoinClockPolicy {
    /**
     * عند الانضمام: الفرق المقيس إن تجاوز [CLOCK_SHIFT_THRESHOLD_MS] يُزاح به `hlc` الصفوف المحلية مرة واحدة،
     * ويُعاد 0 إن لم يتجاوز. يُطبَّق قبل اللقطة الأولى حتى لا تُرفع صفوف بطوابع غير صحيحة.
     */
    fun hlcShiftFor(clockOffsetMs: Long): Long = if (abs(clockOffsetMs) > CLOCK_SHIFT_THRESHOLD_MS) clockOffsetMs else 0L
}

sealed class RestoreGate {
    object Allowed : RestoreGate()

    /** تُمنع الاستعادة: توجد عمليات لم تُرفع وتعذّر رفعها. يُعرض العدد للمدير. */
    data class Blocked(
        val unsentOperations: Int,
    ) : RestoreGate()

    /** تأكيد مزدوج من المدير: تُنفَّذ مع تسجيل عدد العمليات المفقودة في سجل التدقيق. */
    data class ProceedWithLoss(
        val unsentOperations: Int,
    ) : RestoreGate()
}

object RestoreSafetyPolicy {
    /**
     * [unsentOperations] هو ما بقي في `sync_queue` و`sync_outbox` بعد محاولة الرفع الأخيرة.
     * الاستعادة وإعادة التهيئة تمسحان جداول المتجر، فأي عملية غير مرفوعة تضيع.
     */
    fun evaluate(
        unsentOperations: Int,
        managerConfirmedTwice: Boolean,
    ): RestoreGate =
        when {
            unsentOperations <= 0 -> RestoreGate.Allowed
            managerConfirmedTwice -> RestoreGate.ProceedWithLoss(unsentOperations)
            else -> RestoreGate.Blocked(unsentOperations)
        }
}
