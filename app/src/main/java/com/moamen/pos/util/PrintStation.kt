package com.moamen.pos.util

/**
 * محطة طباعة: طابعة واحدة بطريقة اتصالها وعنوانها وعرض ورقها.
 * المحطة الافتراضية بتتبني من إعدادات الطابعة الحالية ([fromSettings]) ومش متخزنة، فسلوك الطباعة ما اتغيّرش،
 * والمحطات الإضافية متخزنة في [PrintStationStore].
 * تصميم الفاتورة وإعدادات المطبخ بتفضل عامة في [PrinterSettings] ومش جزء من المحطة.
 */
data class PrintStation(
    val id: String,
    val connectionType: String,
    val bluetoothDeviceName: String,
    val bluetoothMacAddress: String,
    val networkIpAddress: String,
    val networkPort: Int,
    val paperWidth: Int,
    /** اسم المحطة للعرض («المطبخ»، «البار»...). فاضي في المحطة الافتراضية، وبتتعرض باسمها من الموارد. */
    val name: String = "",
) {
    /**
     * محطة A4 = طابعة النظام وورق A4 ([CONNECTION_SYSTEM] و[PAPER_A4])، المرحلة 7. بتستلم PDF مش بايتات ESC/POS،
     * وأندرويد بيفتح نافذة الطباعة بتاعته فمفيش طباعة صامتة ولا طابور ولا نبضة درج ولا قص ورق.
     */
    val isA4: Boolean get() = connectionType == CONNECTION_SYSTEM && paperWidth == PAPER_A4

    /** قالب المستند المناسب لحجم المحطة ([PrintTemplates]): كامل لـ A4 ومضغوط للحراري. */
    val template: PrintTemplate get() = PrintTemplates.forPaperWidth(paperWidth)

    /**
     * إعدادات الطباعة لما المستند يتبعت لهذه المحطة: تصميم المستند من [base] واتصال وورق المحطة.
     * التوجيه بيحصل قبل توليد البايتات ([PrintDispatcher])، فعرض الورق ([paperWidth]) بيتطبّق على الرسم نفسه.
     * فتح الدرج للمحطة الافتراضية بس (اللي عند الكاشير)، والمحطات الإضافية بتطبع من غير نبضة درج.
     */
    fun applyTo(base: PrinterSettings): PrinterSettings =
        base.copy(
            connectionType = connectionType,
            bluetoothDeviceName = bluetoothDeviceName,
            bluetoothMacAddress = bluetoothMacAddress,
            networkIpAddress = networkIpAddress,
            networkPort = networkPort,
            paperWidth = paperWidth,
            openCashDrawer = base.openCashDrawer && id == DEFAULT_ID,
        )

    companion object {
        const val DEFAULT_ID = "default"

        /** نوع اتصال محطة A4: طابعة النظام (نافذة الطباعة بتاعة أندرويد). */
        const val CONNECTION_SYSTEM = "SYSTEM"

        /** رمز ورق A4 في [paperWidth] (عرضه 210 مم). الحراري 58 و80 بس. */
        const val PAPER_A4 = 210

        /** المحطة الافتراضية = الطابعة الحالية بنفس إعداداتها. */
        fun fromSettings(settings: PrinterSettings): PrintStation =
            PrintStation(
                id = DEFAULT_ID,
                connectionType = settings.connectionType,
                bluetoothDeviceName = settings.bluetoothDeviceName,
                bluetoothMacAddress = settings.bluetoothMacAddress,
                networkIpAddress = settings.networkIpAddress,
                networkPort = settings.networkPort,
                paperWidth = settings.paperWidth,
            )
    }
}
