package com.moamen.pos.util

import com.moamen.pos.data.model.Order

data class PrinterSettings(
    val connectionType: String = "NONE", // "NONE" (لا طابعة)، "BLUETOOTH", "NETWORK", "USB"
    val bluetoothDeviceName: String = "XP-58C Bluetooth Thermal",
    val bluetoothMacAddress: String = DEFAULT_EMPTY_STRING,
    val networkIpAddress: String = "192.168.1.100",
    val networkPort: Int = 9100,
    val paperWidth: Int = 80, // 80 mm (48 chars) or 58 mm (32 chars)
    val showLogo: Boolean = true,
    val logoUri: String = DEFAULT_EMPTY_STRING,
    val logoPreset: String = "RESTAURANT", // "RESTAURANT", "BURGER", "COFFEE", "CHEF"
    val storeName: String = "المتجر",
    val storeSubtitle: String = "مطعم وكافيه - مأكولات ومشروبات",
    val branchName: String = "الفرع الرئيسي",
    val taxNumber: String = DEFAULT_EMPTY_STRING,
    val phone: String = DEFAULT_EMPTY_STRING,
    val address: String = DEFAULT_EMPTY_STRING,
    val welcomeMessage: String = "أهلاً وسهلاً بكم في مطعمنا! نتشرف بخدمتكم دائماً",
    val footerMessage: String = "شكراً لزيارتكم! نتشرف بخدمتكم دائماً",
    val footerNote: String = DEFAULT_EMPTY_STRING,
    val autoPrintOnCheckout: Boolean = false, // فاتورة العميل بس، ومقفولة لحد ما المستخدم يفعّلها
    val openCashDrawer: Boolean = true,
    val autoCutPaper: Boolean = true,
    val printFoodCostMerchantCopy: Boolean = false,
    val copiesCount: Int = 1,
    /** "BOXED" = فاتورة بتصميم الجدول المتصل (صورة) لورق 58mm و80mm، "TEXT" = الفاتورة النصية القديمة. */
    val receiptStyle: String = "BOXED",
    /** عرض الصورة بالنقاط لورق 80mm: 576 (الأشهر) أو 512 لبعض الطابعات. */
    val rasterWidthDots: Int = 576,
    /** "GSV0" (GS v 0، الأشهر) أو "ESC_STAR" (ESC *، للطابعات القديمة). */
    val rasterMode: String = "GSV0",
    /** درجة الغمق: كل بكسل سطوعه أقل من القيمة يتطبع أسود (130 فاتح، 160 عادي، 190 غامق). */
    val rasterThreshold: Int = 160,
    // ---- ما يظهر على فاتورة العميل ----
    val receiptShowAddons: Boolean = true, // الإضافات (جبن زيادة، صلصة...)
    val receiptShowItemNotes: Boolean = false, // تعليقات المطبخ (خاصة بالمطبخ فلا تظهر للعميل افتراضياً)
    val receiptShowItemDiscount: Boolean = true,
    val receiptShowCustomerInfo: Boolean = true, // هاتف وعنوان العميل
    val receiptShowPaymentMethod: Boolean = true,
    val receiptShowTax: Boolean = true,
    val receiptShowDiscount: Boolean = true,
    /** باركود Code128 لرقم الفاتورة أسفل الإيصال (يُمسَح في المرتجعات والإلغاء وسجل الطلبات). */
    val receiptShowBarcode: Boolean = true,
    // ---- فاتورة (بون) المطبخ ----
    val kitchenAutoPrint: Boolean = false, // طباعة بون المطبخ تلقائياً مع إنهاء الفاتورة
    val kitchenShowOrderNumber: Boolean = true,
    val kitchenShowDateTime: Boolean = true,
    val kitchenShowOrderType: Boolean = true,
    val kitchenShowCustomerName: Boolean = true, // العميل / الطاولة
    val kitchenShowDeliveryInfo: Boolean = false, // هاتف وعنوان التوصيل
    val kitchenShowAddons: Boolean = true,
    val kitchenShowItemNotes: Boolean = true,
    // ---- حالة إعدادات التطبيق (غير مخزّنة هنا؛ بتتملي من AppSettings وقت القراءة) ----
    /** الضريبة مفعّلة في إعدادات التطبيق؟ لو لأ، سطر الضريبة ما بيظهرش في الفاتورة. */
    val appTaxEnabled: Boolean = true,
    /** الخصم اليدوي مفعّل في إعدادات التطبيق؟ لو لأ، سطر الخصم ما بيظهرش في الفاتورة. */
    val appDiscountEnabled: Boolean = true,
    /** رقم الطاولة مفعّل في إعدادات التطبيق؟ لو لأ، سطر الطاولة ما بيظهرش في الفاتورة ولا بون التحضير. */
    val appTableNumbersEnabled: Boolean = false,
    /** عنوان سطر الطاولة (من `strings.xml` وقت القراءة، علشان كود التوليد ما بيحملش نصوص). */
    val tableLabel: String = DEFAULT_EMPTY_STRING,
    /** عنوان بون الدفعة الإضافية (من `strings.xml` وقت الطباعة، غير مخزّن). فاضي = من غير عنوان. */
    val kitchenAdditionLabel: String = DEFAULT_EMPTY_STRING,
    /** علامة البند الملغي على بون المطبخ (غير مخزّنة). */
    val kitchenCancelledLabel: String = DEFAULT_EMPTY_STRING,
    /** عنوان بون إلغاء أصناف اتبعتت للمطبخ (غير مخزّن). */
    val kitchenCancelHeader: String = DEFAULT_EMPTY_STRING,
    /**
     * تنبيه «الأفضل A4» اللي بيتحط في آخر تقرير عريض على الورق الحراري (غير مخزّن، من `strings.xml` وقت القراءة).
     * فاضي لما زر «الطباعة على A4» مقفول، فالتقرير بيطلع زي ما كان.
     */
    val wideReportHint: String = DEFAULT_EMPTY_STRING,
    /** عناوين تفصيل الخصم على الإيصال (غير مخزّنة). */
    val discountLabels: ReceiptDiscountLabels = ReceiptDiscountLabels(),
) {
    /** سطر الضريبة يظهر فقط لو مفعّل في إعدادات التطبيق وفي إعدادات الفاتورة. */
    val showTaxRow: Boolean get() = receiptShowTax && appTaxEnabled

    /** سطر الخصم يظهر فقط لو مفعّل في إعدادات التطبيق وفي إعدادات الفاتورة. */
    val showDiscountRow: Boolean get() = receiptShowDiscount && appDiscountEnabled

    /** سطر رقم الطاولة يظهر لو الميزة مفعّلة وعنوانه متوفر. */
    val showTableRow: Boolean get() = appTableNumbersEnabled && tableLabel.isNotBlank()

    /** رقم الطاولة اللي يتكتب على [order]، أو null لو الميزة مقفولة أو الطلب من غير طاولة. */
    fun tableNumberFor(order: Order): String? = order.tableNumber?.takeIf { showTableRow && it.isNotBlank() }
}
