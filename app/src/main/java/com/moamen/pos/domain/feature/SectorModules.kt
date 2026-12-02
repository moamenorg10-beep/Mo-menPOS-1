package com.moamen.pos.domain.feature

import com.moamen.pos.util.AppSettings

/**
 * الوحدات التي يفعّلها كل قطاع تجاري. المصدر الوحيد لما كان موزعاً بين حقول `SectorPreset`
 * (الدُفعات والوصفات والوزن فقط) وإعدادات يدوية.
 *
 * القالب يملك [managed] فقط: كل وحدة فيها تُضبط عند تطبيق القالب على «مفعّلة» إن كانت في وحدات القطاع
 * و«معطّلة» إن لم تكن، كما كان يفعل مع الدُفعات والوصفات والوزن. ما سواها لا يمسّه القالب فيحتفظ كل متجر
 * باختياره: البيع الآجل ونقاط الولاء (تصلحان لكل القطاعات فليستا من تعريف قطاع بعينه)، وخريطة الطاولات،
 * وطباعة A4 والمخزن، والاكتشاف التلقائي، والنسخ التلقائي، والمزامنة (خيارات فرعية أو بنية تحتية).
 */
object SectorModules {
    /** الوحدات التي يضبطها القالب (تُفعَّل أو تُعطَّل) عند تطبيقه. */
    internal val managed: Set<FeatureId> =
        setOf(
            FeatureId.RECIPES,
            FeatureId.BATCH_TRACKING,
            FeatureId.WEIGHT_SALES,
            FeatureId.TABLE_NUMBERS,
            FeatureId.KITCHEN_BATCHES,
            FeatureId.KITCHEN_DISPLAY,
            FeatureId.PRINT_STATIONS,
        )

    private val foodService =
        setOf(
            FeatureId.RECIPES,
            FeatureId.TABLE_NUMBERS,
            FeatureId.KITCHEN_BATCHES,
            FeatureId.KITCHEN_DISPLAY,
            FeatureId.PRINT_STATIONS,
        )

    /** وحدات القطاع [sector] (الأسماء كما في `businessSector`، والقطاع المجهول كالعام). */
    fun forSector(sector: String): Set<FeatureId> =
        when (sector.uppercase()) {
            "RESTAURANT" -> foodService
            "BAKERY" -> setOf(FeatureId.RECIPES)
            "SUPERMARKET" -> setOf(FeatureId.WEIGHT_SALES)
            "PHARMACY" -> setOf(FeatureId.BATCH_TRACKING)
            else -> emptySet()
        }
}

/** نسخة من الإعدادات بمفاتيح وحدات القطاع [sector] (انظر [SectorModules]). */
internal fun AppSettings.withSectorModules(sector: String): AppSettings {
    val enabled = SectorModules.forSector(sector)
    return SectorModules.managed.fold(this) { settings, id -> settings.withStoreSwitch(id, id in enabled) }
}
