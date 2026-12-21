package com.moamen.pos.domain.feature

import com.moamen.pos.util.AppSettings

/**
 * الوحدات التي يفعّلها كل قطاع تجاري. لا قائمة هنا: القطاعات وما يضبطه القالب معرَّفان في سطر كل وحدة
 * في [FeatureCatalog] (`sectors` و`sectorManaged`)، وهذا الكائن يقرأهما من السجل فقط.
 *
 * القالب يملك [managed] فقط: كل وحدة فيها تُضبط عند تطبيق القالب على «مفعّلة» إن كان القطاع في `sectors` الوحدة
 * و«معطّلة» إن لم يكن، كما كان يفعل مع الدُفعات والوصفات والوزن. ما سواها لا يمسّه القالب فيحتفظ كل متجر
 * باختياره: البيع الآجل ونقاط الولاء (تصلحان لكل القطاعات فليستا من تعريف قطاع بعينه)، وخريطة الطاولات،
 * وطباعة A4 والمخزن، والاكتشاف التلقائي، والنسخ التلقائي، والمزامنة (خيارات فرعية أو بنية تحتية).
 */
object SectorModules {
    /** الوحدات التي يضبطها القالب (تُفعَّل أو تُعطَّل) عند تطبيقه. */
    internal val managed: Set<FeatureId> get() = FeatureRegistry.default.sectorManagedModules

    /** وحدات القطاع [sector] (الأسماء كما في `businessSector`، والقطاع المجهول كالعام). */
    fun forSector(sector: String): Set<FeatureId> = FeatureRegistry.default.enabledForSector(sector)
}

/** نسخة من الإعدادات بمفاتيح وحدات القطاع [sector] (انظر [SectorModules]). */
internal fun AppSettings.withSectorModules(sector: String): AppSettings {
    val enabled = SectorModules.forSector(sector)
    return SectorModules.managed.fold(this) { settings, id -> settings.withStoreSwitch(id, id in enabled) }
}
