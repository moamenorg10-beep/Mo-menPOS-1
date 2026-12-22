package com.moamen.pos.domain.feature

/**
 * معرّف كل وحدة اختيارية في التطبيق. الاسم ثابت لأنه مفتاح في السجل والاختبارات،
 * فلا يُعاد تسميته بعد الإصدار الأول إلا مع ترحيل.
 */
enum class FeatureId {
    RECIPES,
    BATCH_TRACKING,
    WEIGHT_SALES,
    SCALE_BARCODE,
    STOCK_COUNT,
    REORDER,
    NESTED_CATEGORIES,
    MULTI_BARCODES,
    CREDIT_SALES,
    LOYALTY_POINTS,
    TABLE_NUMBERS,
    TABLE_MAP,
    KITCHEN_BATCHES,
    KITCHEN_DISPLAY,
    PRINT_STATIONS,
    A4_PRINTING,
    WAREHOUSE_PRINTING,
    AUTO_DISCOVERY,
    SYNC,
    AUTO_BACKUP,
    CALLER_ID,
    PRICING_RULES,
}

/** أدنى مستوى خطة تُتاح فيه الوحدة. */
internal enum class FeatureTier {
    BASIC,
    ADVANCED,
}

/**
 * خطة الترخيص الحالية للمتجر.
 * التجريبية تفتح كل الوحدات لمدة محدودة، والأساسية تفتح وحدات [FeatureTier.BASIC] فقط،
 * والمتقدمة تفتح الكل.
 */
enum class LicensePlan {
    TRIAL,
    BASIC,
    ADVANCED,
    ;

    /** true إذا كانت هذه الخطة تشمل وحدات المستوى [tier]. */
    internal fun includes(tier: FeatureTier): Boolean =
        when (this) {
            TRIAL, ADVANCED -> true
            BASIC -> tier == FeatureTier.BASIC
        }
}

/**
 * حالة وصول المتجر إلى وحدة. الترتيب مهم: OFF < READ_ONLY < ON (الأضعف يغلب عند الاعتماديات).
 *
 * - [OFF]: الوحدة غير مفعّلة في المتجر أو تعتمد على وحدة مغلقة: تُخفى شاشاتها وتُمنع عملياتها.
 * - [READ_ONLY]: مفعّلة لكن الخطة لا تشملها (تخفيض خطة أو انتهاء تجربة): بياناتها تبقى مقروءة
 *   ويُمنع الإنشاء والتعديل. لا تُحذف بيانات أي وحدة بسبب الترخيص.
 * - [ON]: تعمل بالكامل.
 */
enum class FeatureAccess {
    OFF,
    READ_ONLY,
    ON,
}

/**
 * قسم الوحدة في شاشة «الوحدات» (والإعدادات). المجموعات في الواجهة تُبنى من هذا الحقل،
 * فلا تُوضع وحدة في قسم غير قسمها.
 */
enum class FeatureSection {
    STOCK,
    CUSTOMERS,
    TABLES,
    PRINTING,

    /** وحدات لها قسمها التفصيلي في تبويب «البيانات» (المزامنة والنسخ التلقائي). */
    DATA,
}

/**
 * وصف وحدة اختيارية: كل ما يخصها في مكان واحد.
 *
 * @param id المعرّف.
 * @param tier أدنى خطة تتيحها.
 * @param dependsOn وحدات يجب أن تعمل أولاً (لا تعمل هذه الوحدة بأقوى من أضعف اعتمادية لها).
 * @param section قسمها في الإعدادات. إلزامي في السجل الفعلي ([FeatureRegistry.default]).
 * @param tables الجداول التي تملكها هذه الوحدة وحدها. تصنيفها (متزامن أو محلي) من `SyncPolicy`، فلا يتكرر هنا.
 *   إيقاف الوحدة لا يحذف بياناتها (قاعدة ثابتة)، فالجدول يبقى في المخطط والنسخ الاحتياطي.
 * @param permissions مفاتيح الصلاحيات (أسماء `Permission`) التي تخص الوحدة.
 * @param routes مفاتيح مسارات الشاشات التي تقوم عليها (تُربط بالمسارات الفعلية في `featureRouteKey`).
 * @param sectors القطاعات التي يُفعِّل قالبها هذه الوحدة (أسماء `businessSector` بحروف كبيرة).
 * @param sectorManaged true إذا كان القالب يضبط الوحدة عند تطبيقه (تُفعَّل في [sectors] وتُعطَّل في غيرها).
 */
internal data class FeatureModule(
    val id: FeatureId,
    val tier: FeatureTier,
    val dependsOn: Set<FeatureId> = emptySet(),
    val section: FeatureSection? = null,
    val tables: Set<String> = emptySet(),
    val permissions: Set<String> = emptySet(),
    val routes: Set<String> = emptySet(),
    val sectors: Set<String> = emptySet(),
    val sectorManaged: Boolean = false,
)
