package com.moamen.pos.ui.screens.reports

/*
 * خطة صفحة الاستعلامات — المرحلة 1: كتالوج التقارير.
 * كل استعلام تعريف واحد [ReportDef]؛ الشاشة تُبنى منه، ولا يوجد أي منطق واجهة في هذا الملف
 * (لذلك يُختبر كوحدة عادية). ترتيب [ReportCatalog.all] هو ترتيب الظهور في الصفحة.
 *
 * عدد الصفوف 53: المتجر 2، المبيعات 9، العملاء 13، المشتريات 4، الموردون 11، المخازن 6،
 * الصندوق والمصروفات 6، الإقرار الضريبي 2. (عروض الأسعار وطلبات الشراء والشيك ورأس المال والزكاة
 * ملغاة من الخطة نهائيًا ولا تظهر هنا.)
 */

/** أقسام الصفحة (العناوين الحمراء) بترتيب ظهورها. */
enum class ReportSection(
    val titleAr: String,
) {
    STORE("المتجر"),
    SALES("المبيعات"),
    CUSTOMERS("العملاء"),
    PURCHASES("المشتريات"),
    SUPPLIERS("الموردون"),
    INVENTORY("المخازن"),
    CASH_EXPENSES("الصندوق والمصروفات"),
    TAX("الإقرار الضريبي"),
}

/** جاهزية الاستعلام بالبيانات الحالية (القسم 3 من الخطة): جاهز، أو ممكن بقيد مذكور في [ReportDef.limitationAr]. */
enum class ReportReadiness { READY, LIMITED }

/** معامل يُختار قبل فتح التقرير (عبر SearchableDropdown). */
enum class ReportParam(
    val labelAr: String,
) {
    CUSTOMER("العميل"),
    SUPPLIER("المورد"),
    PRODUCT("المنتج"),
    CATEGORY("التصنيف"),
    ACCOUNT("الحساب"),

    /** فلتر اختياري لتقارير المبيعات (لا يطلبه صف في [ReportDef.params]؛ اسمه من strings.xml). */
    USER(""),
}

/** القيمة المختارة لمعامل: [key] معرّف ثابت (رقم السجل أو النص) و[label] الاسم المعروض. */
data class ReportParamValue(
    val key: String,
    val label: String,
)

/** مفتاح تبديل داخل صف الاستعلام (كشف الحساب، الجرد، حركة الصندوق). */
data class ReportOption(
    val key: String,
    val labelAr: String,
    val defaultOn: Boolean = false,
)

/** خيار الدفع في قسم الصندوق: نقدًا / بطاقة فقط (لا «شيك» بقرار المستخدم). */
enum class ReportCashMethod(
    val labelAr: String,
) {
    CASH("نقدًا"),
    CARD("بطاقة"),
}

/** يرجع [ReportCashMethod] من الاسم المحفوظ، والافتراضي نقدًا إن كان فارغًا أو غير معروف. */
fun reportCashMethodOf(name: String?): ReportCashMethod = ReportCashMethod.values().firstOrNull { it.name == name } ?: ReportCashMethod.CASH

/**
 * المحتوى الذي كان يعرضه التبويب القديم ويُنقل إلى صفه الجديد دون تغيير في سلوكه.
 * يُحذف الصف من هذه القائمة حين يُبنى تقريره الجديد في مرحلته.
 */
enum class LegacyReportView {
    PROFIT_SUMMARY,
    SALES_INVOICES,
    PURCHASE_INVOICES,
    SALES_RETURNS,
    PURCHASE_RETURNS,
}

data class ReportDef(
    val id: String,
    val section: ReportSection,
    val titleAr: String,
    /** رقم مرحلة الخطة التي يُبنى فيها تقرير هذا الصف. */
    val phase: Int,
    val readiness: ReportReadiness = ReportReadiness.READY,
    /** سبب القيد للصفوف ⚠️ (يظهر في ملاحظات التقرير). */
    val limitationAr: String? = null,
    val params: List<ReportParam> = emptyList(),
    val options: List<ReportOption> = emptyList(),
    /** صف حركة الصندوق فقط: يعرض خيار نقدًا / بطاقة. */
    val hasCashMethodChoice: Boolean = false,
    val legacyView: LegacyReportView? = null,
    /** عنوان من strings.xml للصفوف الأحدث؛ تعرضه القائمة وتضعه في [titleAr] قبل الفتح. */
    val titleRes: Int = 0,
)

/** مفتاح حالة المفتاح المبدّل داخل خرائط الواجهة والتخزين. */
fun reportOptionStateKey(
    def: ReportDef,
    option: ReportOption,
): String = def.id + "." + option.key

/** كل ما يلزم لبناء تقرير واحد: الصف + الفترة + المعاملات + حالة المفاتيح + طريقة الدفع. */
data class ReportRequest(
    val def: ReportDef,
    val fromMillis: Long,
    val toMillis: Long,
    val params: Map<ReportParam, ReportParamValue> = emptyMap(),
    val options: Map<String, Boolean> = emptyMap(),
    val cashMethod: ReportCashMethod? = null,
) {
    /** حالة مفتاح معيّن (الافتراضي إن لم تُحفظ له حالة). */
    fun isOptionOn(key: String): Boolean {
        val stored = options[key]
        if (stored != null) return stored
        return def.options.firstOrNull { it.key == key }?.defaultOn ?: false
    }
}

object ReportCatalog {
    // مفاتيح كشف الحساب (العميل والمورد بالمفاتيح نفسها)
    private val STATEMENT_OPTIONS =
        listOf(
            ReportOption("detailed", "تفصيلي"),
            ReportOption("hide_balance_column", "إخفاء عمود الرصيد"),
            ReportOption("hide_opening_balance", "إخفاء رصيد ما قبل الفترة"),
            ReportOption("show_cash_invoices", "إظهار الفواتير النقدية"),
        )

    private val INVENTORY_OPTIONS =
        listOf(
            ReportOption("show_zero_and_available", "إظهار الكميات المنتهية/المتوفرة"),
        )

    // مفاتيح حركة الصندوق (المرحلة 6): «تفصيلي» يضيف عمود «بواسطة» (نقدًا) أو «العميل» (بطاقة)،
    // و«إخفاء عمود الرصيد» يحذف عمود الرصيد وصف الرصيد الافتتاحي.
    private val CASH_MOVEMENT_OPTIONS =
        listOf(
            ReportOption("detailed", "تفصيلي"),
            ReportOption("hide_balance_column", "إخفاء عمود الرصيد"),
        )

    private const val NO_OPENING_BALANCE = "لا رصيد افتتاحي مخزَّن: يُحسب «الرصيد قبل الفترة» من الحركات."
    private const val NO_VOUCHER_ENTITY = "لا كيان سندات: تُشتق من الدفعات وحركات الصندوق بلا أرقام سندات."
    private const val NO_PAYMENT_METHOD = "طريقة الدفع غير مخزَّنة: الكل نقدي."
    private const val NO_PURCHASE_TAX = "لا ضريبة مشتريات: الإقرار = ضريبة المبيعات ناقص المرتجع فقط."

    val all: List<ReportDef> =
        listOf(
            // ---------- المتجر (المرحلة 2) ----------
            ReportDef("store_movement", ReportSection.STORE, "عرض حركة المتجر", phase = 2),
            ReportDef("store_movement_chart", ReportSection.STORE, "عرض حركة المتجر — رسم بياني", phase = 2),
            // ---------- المبيعات (المرحلة 2) ----------
            ReportDef("sales_report", ReportSection.SALES, "تقرير بالمبيعات", phase = 2),
            ReportDef(
                "sales_profit",
                ReportSection.SALES,
                "تقارير الأرباح",
                phase = 2,
                legacyView = LegacyReportView.PROFIT_SUMMARY,
            ),
            ReportDef(
                "sales_invoices",
                ReportSection.SALES,
                "عرض فواتير المبيعات",
                phase = 2,
                legacyView = LegacyReportView.SALES_INVOICES,
            ),
            ReportDef("sales_discounts", ReportSection.SALES, "تقرير بالخصومات", phase = 2),
            ReportDef("sales_credit_invoices", ReportSection.SALES, "تقرير بالفواتير الآجل", phase = 2),
            ReportDef(
                "sales_returns",
                ReportSection.SALES,
                "تقرير بالفواتير المرتجع — مبيعات",
                phase = 2,
                legacyView = LegacyReportView.SALES_RETURNS,
            ),
            ReportDef("sales_cancelled", ReportSection.SALES, "تقرير بفواتير المبيعات التي تم إلغاؤها", phase = 2),
            ReportDef(
                "tax_by_item",
                ReportSection.SALES,
                "إجمالي الضرائب حسب الصنف",
                phase = 2,
            ),
            ReportDef("tax_by_customer", ReportSection.SALES, "إجمالي الضرائب حسب العميل", phase = 2),
            // ---------- العملاء (المرحلة 3) ----------
            // إحصائيات العملاء القديمة (العدد، نقاط الولاء، الفواتير المرتبطة) نُقلت إلى ملخص «ذمم العملاء» (المرحلة 3).
            ReportDef("customers_receivables", ReportSection.CUSTOMERS, "ذمم العملاء", phase = 3),
            ReportDef(
                "customer_statement",
                ReportSection.CUSTOMERS,
                "كشف حساب عميل",
                phase = 3,
                params = listOf(ReportParam.CUSTOMER),
                options = STATEMENT_OPTIONS,
            ),
            ReportDef(
                "customer_reconciliation",
                ReportSection.CUSTOMERS,
                "تقرير مطابقة حساب العميل",
                phase = 3,
                params = listOf(ReportParam.CUSTOMER),
            ),
            ReportDef(
                "customer_opening_cash",
                ReportSection.CUSTOMERS,
                "تقرير بحركة الرصيد الافتتاحي والنقد للعميل",
                phase = 3,
                readiness = ReportReadiness.LIMITED,
                limitationAr = NO_OPENING_BALANCE,
                params = listOf(ReportParam.CUSTOMER),
            ),
            ReportDef(
                "customer_invoices",
                ReportSection.CUSTOMERS,
                "تقرير بالفواتير لعميل",
                phase = 3,
                params = listOf(ReportParam.CUSTOMER),
            ),
            ReportDef(
                "customer_invoices_total",
                ReportSection.CUSTOMERS,
                "تقرير بالفواتير لعميل — إجمالي",
                phase = 3,
                params = listOf(ReportParam.CUSTOMER),
            ),
            ReportDef(
                "customer_returns",
                ReportSection.CUSTOMERS,
                "تقرير بالفواتير المرتجع لعميل",
                phase = 3,
                params = listOf(ReportParam.CUSTOMER),
            ),
            ReportDef(
                "customer_receipts",
                ReportSection.CUSTOMERS,
                "تقرير بسندات القبض لعميل",
                phase = 3,
                readiness = ReportReadiness.LIMITED,
                limitationAr = NO_VOUCHER_ENTITY,
                params = listOf(ReportParam.CUSTOMER),
            ),
            ReportDef(
                "customer_payment_vouchers",
                ReportSection.CUSTOMERS,
                "تقرير بسندات الصرف لعميل",
                phase = 3,
                readiness = ReportReadiness.LIMITED,
                limitationAr = NO_VOUCHER_ENTITY,
                params = listOf(ReportParam.CUSTOMER),
            ),
            ReportDef(
                "customer_settlement_movement",
                ReportSection.CUSTOMERS,
                "تقرير بحركة التسديد لعميل",
                phase = 3,
                params = listOf(ReportParam.CUSTOMER),
            ),
            ReportDef(
                "customer_items_total",
                ReportSection.CUSTOMERS,
                "تقرير إجمالي حسب الصنف لعميل",
                phase = 3,
                params = listOf(ReportParam.CUSTOMER),
            ),
            ReportDef("customers_payments_movement", ReportSection.CUSTOMERS, "تقرير بحركة السداد للعملاء", phase = 3),
            ReportDef(
                "customers_payments_by_method",
                ReportSection.CUSTOMERS,
                "تقرير بحركة السداد للعملاء حسب طريقة الدفع",
                phase = 3,
            ),
            // ---------- المشتريات (المرحلة 4) ----------
            ReportDef("purchases_report", ReportSection.PURCHASES, "تقرير المشتريات", phase = 4),
            ReportDef(
                "purchase_invoices",
                ReportSection.PURCHASES,
                "عرض فواتير المشتريات",
                phase = 4,
                legacyView = LegacyReportView.PURCHASE_INVOICES,
            ),
            ReportDef(
                "purchase_returns",
                ReportSection.PURCHASES,
                "تقرير بالفواتير المرتجع — مشتريات",
                phase = 4,
                legacyView = LegacyReportView.PURCHASE_RETURNS,
            ),
            ReportDef("purchase_cancelled", ReportSection.PURCHASES, "تقرير بفواتير المشتريات التي تم إلغاؤها", phase = 4),
            // ---------- الموردون (المرحلة 4) ----------
            ReportDef("suppliers_remaining", ReportSection.SUPPLIERS, "تقرير بالمتبقي للموردين", phase = 4),
            ReportDef(
                "supplier_statement",
                ReportSection.SUPPLIERS,
                "كشف حساب مورد",
                phase = 4,
                params = listOf(ReportParam.SUPPLIER),
                options = STATEMENT_OPTIONS,
            ),
            ReportDef(
                "supplier_opening_cash",
                ReportSection.SUPPLIERS,
                "تقرير الرصيد الافتتاحي والنقد للمورد",
                phase = 4,
                readiness = ReportReadiness.LIMITED,
                limitationAr = NO_OPENING_BALANCE,
                params = listOf(ReportParam.SUPPLIER),
            ),
            ReportDef(
                "supplier_invoices",
                ReportSection.SUPPLIERS,
                "تقرير بالفواتير لمورد",
                phase = 4,
                params = listOf(ReportParam.SUPPLIER),
            ),
            ReportDef(
                "supplier_invoices_total",
                ReportSection.SUPPLIERS,
                "تقرير بالفواتير لمورد — إجمالي",
                phase = 4,
                params = listOf(ReportParam.SUPPLIER),
            ),
            ReportDef(
                "supplier_payment_vouchers",
                ReportSection.SUPPLIERS,
                "تقرير بسندات الصرف لمورد",
                phase = 4,
                readiness = ReportReadiness.LIMITED,
                limitationAr = NO_VOUCHER_ENTITY,
                params = listOf(ReportParam.SUPPLIER),
            ),
            ReportDef(
                "supplier_receipts",
                ReportSection.SUPPLIERS,
                "تقرير بسندات القبض لمورد",
                phase = 4,
                readiness = ReportReadiness.LIMITED,
                limitationAr = NO_VOUCHER_ENTITY,
                params = listOf(ReportParam.SUPPLIER),
            ),
            ReportDef(
                "supplier_settlement_movement",
                ReportSection.SUPPLIERS,
                "تقرير بحركة التسديد لمورد",
                phase = 4,
                params = listOf(ReportParam.SUPPLIER),
            ),
            ReportDef(
                "supplier_items_total",
                ReportSection.SUPPLIERS,
                "تقرير إجمالي حسب الصنف لمورد",
                phase = 4,
                params = listOf(ReportParam.SUPPLIER),
            ),
            ReportDef("suppliers_payments_movement", ReportSection.SUPPLIERS, "تقرير بحركة السداد للموردين", phase = 4),
            ReportDef(
                "suppliers_payments_by_method",
                ReportSection.SUPPLIERS,
                "تقرير بحركة السداد للموردين حسب طريقة الدفع",
                phase = 4,
                readiness = ReportReadiness.LIMITED,
                limitationAr = NO_PAYMENT_METHOD,
            ),
            // ---------- المخازن (المرحلة 5؛ التصنيف بعد 5-أ) ----------
            ReportDef(
                "inventory_stocktake",
                ReportSection.INVENTORY,
                "جرد مخزني",
                phase = 5,
                options = INVENTORY_OPTIONS,
            ),
            ReportDef("inventory_by_category", ReportSection.INVENTORY, "جرد مخزني حسب التصنيف", phase = 5),
            ReportDef(
                "inventory_for_category",
                ReportSection.INVENTORY,
                "جرد مخزني لتصنيف",
                phase = 5,
                params = listOf(ReportParam.CATEGORY),
            ),
            ReportDef("products_by_expiry", ReportSection.INVENTORY, "تقرير المنتجات حسب تاريخ الانتهاء", phase = 5),
            ReportDef(
                "product_movement",
                ReportSection.INVENTORY,
                "تقرير حركة منتج",
                phase = 5,
                params = listOf(ReportParam.PRODUCT),
            ),
            ReportDef("damaged_products", ReportSection.INVENTORY, "تقرير المنتجات التالفة", phase = 5),
            // ---------- الصندوق والمصروفات (المرحلة 6) ----------
            ReportDef(
                "cash_movement",
                ReportSection.CASH_EXPENSES,
                "تقرير حركة الصندوق",
                phase = 6,
                options = CASH_MOVEMENT_OPTIONS,
                hasCashMethodChoice = true,
            ),
            ReportDef("expenses_report", ReportSection.CASH_EXPENSES, "تقرير بالمصروفات", phase = 6),
            ReportDef("expenses_by_account", ReportSection.CASH_EXPENSES, "تقرير بالمصروفات حسب الحساب", phase = 6),
            ReportDef(
                "expenses_for_account",
                ReportSection.CASH_EXPENSES,
                "تقرير بالمصروفات لحساب",
                phase = 6,
                params = listOf(ReportParam.ACCOUNT),
            ),
            ReportDef("expenses_by_statement", ReportSection.CASH_EXPENSES, "تقرير بالمصروفات حسب البيان", phase = 6),
            ReportDef(
                "expenses_by_payment_method",
                ReportSection.CASH_EXPENSES,
                "تقرير بالمصروفات حسب طريقة الدفع",
                phase = 6,
                readiness = ReportReadiness.LIMITED,
                limitationAr = NO_PAYMENT_METHOD,
            ),
            // ---------- الإقرار الضريبي (المرحلة 7) ----------
            ReportDef(
                "tax_return",
                ReportSection.TAX,
                "تقرير بالإقرار الضريبي",
                phase = 7,
                readiness = ReportReadiness.LIMITED,
                limitationAr = NO_PURCHASE_TAX,
            ),
            ReportDef(
                "tax_return_with_returns",
                ReportSection.TAX,
                "تقرير بالإقرار الضريبي مع المرتجع",
                phase = 7,
                readiness = ReportReadiness.LIMITED,
                limitationAr = NO_PURCHASE_TAX,
            ),
        ) + OPS_REPORT_DEFS

    /** الأقسام بترتيب الظهور، لكل قسم صفوفه بترتيب الكتالوج. */
    val sections: List<Pair<ReportSection, List<ReportDef>>> =
        ReportSection.values().map { section -> section to all.filter { it.section == section } }

    private val idIndex: Map<String, ReportDef> = all.associateBy { it.id }

    fun byId(id: String): ReportDef? = idIndex[id]

    /** استعلامات تُظهر التكلفة أو الربح: لا تُفتح إلا بصلاحية «عرض التكلفة والربح» (`ActionPermission.COST_VIEW`). */
    val costRestrictedIds: Set<String> = setOf("sales_profit", "inventory_stocktake", "inventory_by_category", "inventory_for_category")

    /** تعريف تقرير الأرباح (تفتحه أيقونة العرض أعلى الصفحة). */
    val profitSummary: ReportDef get() = idIndex.getValue("sales_profit")
}
