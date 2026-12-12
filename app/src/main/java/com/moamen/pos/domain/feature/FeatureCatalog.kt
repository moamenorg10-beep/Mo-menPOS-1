package com.moamen.pos.domain.feature

/**
 * تعريف الوحدات الاختيارية الحالية وخطة كل منها (قرار الخطط المعتمد):
 * الأساسية = النواة وما يلزمها، والمتقدمة = الوصفات والمطبخ والطاولات ومحطات الطباعة والمزامنة والنسخ التلقائي.
 *
 * لتغيير خطة وحدة يُعدَّل سطرها هنا فقط. الاعتماديات منقولة من تعليقات `AppSettings`
 * (خريطة الطاولات تحتاج رقم الطاولة، وA4 والاكتشاف التلقائي يحتاجان محطات الطباعة).
 */
internal object FeatureCatalog {
    val modules: List<FeatureModule> =
        listOf(
            FeatureModule(FeatureId.RECIPES, FeatureTier.ADVANCED),
            FeatureModule(FeatureId.BATCH_TRACKING, FeatureTier.BASIC),
            FeatureModule(FeatureId.WEIGHT_SALES, FeatureTier.BASIC),
            FeatureModule(FeatureId.SCALE_BARCODE, FeatureTier.BASIC),
            FeatureModule(FeatureId.CREDIT_SALES, FeatureTier.BASIC),
            FeatureModule(FeatureId.LOYALTY_POINTS, FeatureTier.BASIC),
            FeatureModule(FeatureId.TABLE_NUMBERS, FeatureTier.ADVANCED),
            FeatureModule(FeatureId.TABLE_MAP, FeatureTier.ADVANCED, setOf(FeatureId.TABLE_NUMBERS)),
            FeatureModule(FeatureId.KITCHEN_BATCHES, FeatureTier.ADVANCED),
            FeatureModule(FeatureId.KITCHEN_DISPLAY, FeatureTier.ADVANCED),
            FeatureModule(FeatureId.PRINT_STATIONS, FeatureTier.ADVANCED),
            FeatureModule(FeatureId.A4_PRINTING, FeatureTier.ADVANCED, setOf(FeatureId.PRINT_STATIONS)),
            FeatureModule(FeatureId.WAREHOUSE_PRINTING, FeatureTier.ADVANCED),
            FeatureModule(FeatureId.AUTO_DISCOVERY, FeatureTier.ADVANCED, setOf(FeatureId.PRINT_STATIONS)),
            FeatureModule(FeatureId.SYNC, FeatureTier.ADVANCED),
            FeatureModule(FeatureId.AUTO_BACKUP, FeatureTier.ADVANCED),
            FeatureModule(FeatureId.CALLER_ID, FeatureTier.ADVANCED),
        )
}
