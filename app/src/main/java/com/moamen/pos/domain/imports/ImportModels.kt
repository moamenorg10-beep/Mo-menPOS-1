package com.moamen.pos.domain.imports

/** ما يُستورد: منتجات بيع (ومعها صنف مخزونها) أو مواد مخزن فقط. */
enum class ImportTarget {
    PRODUCTS,
    STOCK_ITEMS,
}

/** حقول يمكن ربطها بأعمدة الملف. [targets] الأهداف التي يظهر فيها الحقل. */
enum class ImportField(
    val targets: Set<ImportTarget>,
) {
    NAME(ImportTarget.entries.toSet()),
    BARCODE(ImportTarget.entries.toSet()),
    CATEGORY(ImportTarget.entries.toSet()),
    PRICE(setOf(ImportTarget.PRODUCTS)),
    WHOLESALE_PRICE(setOf(ImportTarget.PRODUCTS)),
    COST(ImportTarget.entries.toSet()),
    UNIT(ImportTarget.entries.toSet()),
    OPENING_QTY(ImportTarget.entries.toSet()),
    MIN_ALERT(ImportTarget.entries.toSet()),
    PREFERRED_QTY(ImportTarget.entries.toSet()),
    TAX_RATE(setOf(ImportTarget.PRODUCTS)),
    DESCRIPTION(setOf(ImportTarget.PRODUCTS)),
}

/** سياسة الصف المطابق لصنف موجود. */
enum class DuplicatePolicy {
    /** لا يُلمس الموجود. */
    SKIP,

    /** تُملأ الحقول الفارغة فقط. */
    MERGE,

    /** قيم الملف غير الفارغة تحل محل الموجود. */
    UPDATE,
}

enum class ImportError {
    MISSING_NAME,
    MISSING_PRICE,
    BAD_NUMBER,
    BARCODE_TAKEN,
    DUPLICATE_IN_FILE,
    AMBIGUOUS_NAME,
}

/** صنف موجود للمطابقة (منتج أو مادة حسب الهدف). صفر أو null = حقل فارغ. */
data class ExistingItem(
    val id: Long,
    val name: String,
    val barcode: String?,
    val price: Long = 0L,
    val wholesalePrice: Long = 0L,
    val costMilli: Long = 0L,
    val minAlert: Long = 0L,
    val preferredQty: Long = 0L,
    val hasCategory: Boolean = false,
    val hasDescription: Boolean = false,
    val hasTaxRate: Boolean = false,
    /** للمنتج: له صنف مخزون مرتبط (فتُطبَّق عليه التكلفة وحدود المخزون). */
    val hasStock: Boolean = true,
)

data class ImportSnapshot(
    val items: List<ExistingItem>,
    /** كل باركود مستعمل في أي جدول. */
    val usedBarcodes: Set<String>,
    /** نسب الضريبة المئوية القائمة: معرّفها حسب قيمتها بالأجزاء من عشرة آلاف. */
    val taxRateByBasisPoints: Map<Long, Long>,
    /** نسب الضريبة القائمة حسب اسمها بحروف صغيرة. */
    val taxRateByName: Map<String, Long>,
)

/** قيم صف بعد تحويلها للوحدات المخزَّنة. null = لا قيمة في الملف أو لا يُطبَّق على الموجود. */
data class ImportValues(
    val name: String? = null,
    val barcode: String? = null,
    val category: String? = null,
    val price: Long? = null,
    val wholesalePrice: Long? = null,
    val costMilli: Long? = null,
    val unit: String? = null,
    val openingQty: Long? = null,
    val minAlert: Long? = null,
    val preferredQty: Long? = null,
    /** نسبة قائمة. */
    val taxRateId: Long? = null,
    /** نسبة غير موجودة تُنشأ عند التنفيذ (أجزاء من عشرة آلاف). */
    val newTaxBasisPoints: Long? = null,
    val description: String? = null,
) {
    /** هل في القيم ما يُكتب (لصف مطابق). */
    val changesSomething: Boolean get() = this != ImportValues()

    /** هل تمس المخزون أو التكلفة (فتحتاج صلاحية تعديل المخزون). */
    val touchesStock: Boolean get() = costMilli != null || openingQty != null
}

enum class RowAction {
    CREATE,
    CHANGE,
    SKIP,
    ERROR,
}

data class PlannedRow(
    val rowNumber: Int,
    val action: RowAction,
    val label: String,
    val values: ImportValues = ImportValues(),
    val existingId: Long? = null,
    val error: ImportError? = null,
    val errorField: ImportField? = null,
    /** رصيد افتتاحي في الملف لصنف موجود: يُهمل (يُعدَّل رصيده بالجرد أو المشتريات). */
    val openingIgnored: Boolean = false,
)

data class ImportPlan(
    val rows: List<PlannedRow>,
) {
    fun count(action: RowAction): Int = rows.count { it.action == action }

    val newTaxRates: List<Long> get() = rows.mapNotNull { it.values.newTaxBasisPoints }.distinct().sorted()

    val openingIgnoredCount: Int get() = rows.count { it.openingIgnored }

    val touchesStock: Boolean get() = rows.any { it.values.touchesStock }
}

/** طلب تنفيذ استيراد: كل ما اختاره المستخدم في المعالج. */
data class ImportRequest(
    val target: ImportTarget,
    val policy: DuplicatePolicy,
    val mapping: Map<ImportField, Int>,
    val table: CsvTable,
    /** false = تُهمل نسب الضريبة غير الموجودة (لم يوافق المستخدم على إنشائها). */
    val createMissingTaxRates: Boolean,
    /** وحدة الصف الجديد الذي لا وحدة له في الملف. */
    val defaultUnit: String,
    val userId: Long?,
)

data class ImportOutcome(
    val created: Int,
    val changed: Int,
    val skipped: Int,
    val failed: Int,
    val taxRatesCreated: Int,
)
