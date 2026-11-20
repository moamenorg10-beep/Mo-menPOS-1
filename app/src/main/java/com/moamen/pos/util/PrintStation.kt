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
