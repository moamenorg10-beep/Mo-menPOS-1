package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.PrinterSettings

/**
 * ما يحتاجه أي ViewModel يطبع أو يعاين إيصالاً: إعدادات التطبيق الحالية، إعدادات الإيصال (الطابعة مع حالتي
 * الضريبة والخصم)، اسم الكاشير، ومعرّف المستخدم الحالي. يقرأ كل قيمة وقت الاستدعاء ولا يحتفظ بنتيجة سابقة.
 *
 * كان هذا الكود داخل [SettingsPrintingOperations]؛ نُقل إلى هنا حرفياً كي تستعمله بقية الـViewModels
 * (الطلبات والمرتجعات) دون أن تعتمد على [PosViewModel]، و[SettingsPrintingOperations] يفوّض إليه.
 */
internal class ReceiptContext(
    private val settingsState: SettingsState,
    private val repository: PosRepository,
    private val currentUser: () -> User?,
    private val tableLabel: String = "",
) {
    fun appSettings(): AppSettings = settingsState.appSettings.value

    /**
     * إعدادات الطابعة + حالة تفعيل الضريبة والخصم ورقم الطاولة الحالية من إعدادات التطبيق (لإخفاء ما هو معطّل في الفاتورة).
     * [tableLabel] عنوان سطر الطاولة من `strings.xml` (بيجي من اللي بيبني الكلاس لأنه بيحتاج Context).
     */
    fun receiptSettings(): PrinterSettings =
        settingsState.printerSettings.value.copy(
            appTaxEnabled = settingsState.appSettings.value.enableVatTax,
            appDiscountEnabled = settingsState.appSettings.value.enableManualDiscount,
            appTableNumbersEnabled = settingsState.features.isVisible(FeatureId.TABLE_NUMBERS),
            tableLabel = tableLabel,
        )

    /** اسم المستخدم (الكاشير) الذي أنشأ الطلب؛ وإن لم يوجد يُستخدم المستخدم الحالي. */
    suspend fun cashierNameFor(order: Order): String {
        val u = order.userId?.let { repository.getUserById(it) } ?: currentUser()
        return if (u == null) "" else u.displayName.ifBlank { u.username }
    }

    fun currentUserId(): Long? = currentUser()?.id
}
