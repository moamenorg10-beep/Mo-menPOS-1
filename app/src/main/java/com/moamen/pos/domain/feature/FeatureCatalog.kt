package com.moamen.pos.domain.feature

/**
 * تعريف الوحدات الاختيارية الحالية وكل ما يخصها: خطتها، واعتمادياتها، وقسمها في الإعدادات،
 * وجداولها، وصلاحياتها، ومساراتها، والقطاعات التي يفعّلها قالبها.
 * الخطط (قرار الخطط المعتمد): الأساسية = النواة وما يلزمها، والمتقدمة = الوصفات والمطبخ والطاولات
 * ومحطات الطباعة والمزامنة والنسخ التلقائي ومعرّف المتصل.
 *
 * لتغيير خطة وحدة أو قطاعها يُعدَّل سطرها هنا فقط. الاعتماديات منقولة من تعليقات `AppSettings`
 * (خريطة الطاولات تحتاج رقم الطاولة، وA4 والاكتشاف التلقائي يحتاجان محطات الطباعة).
 *
 * **كل جدول في المخطط يجب أن يظهر هنا مرة واحدة بالضبط:** في `tables` لوحدة تملكه، أو في [coreTables]
 * إن كان من النواة. يفرض ذلك اختبار `FeatureCatalogCoverageTest` وقاعدة `module-tables-registered`
 * في `scripts/check_architecture.py`، فلا يُضاف جدول بلا قرار صريح عمّن يملكه.
 */
internal object FeatureCatalog {
    /** أسماء القطاعات المعروفة (`businessSector`) بحروف كبيرة؛ قطاع في [FeatureModule.sectors] خارجها خطأ. */
    val knownSectors: Set<String> =
        setOf("RESTAURANT", "BAKERY", "SUPERMARKET", "PHARMACY", "RETAIL", "ELECTRONICS", "GENERAL")

    /**
     * جداول النواة: لا تتبع وحدة اختيارية ولا تُخفى بإيقاف أي وحدة.
     * `promotions` و`promotion_items` و`customer_discounts` و`price_lists` و`price_list_items` مؤقتاً هنا: وحدتها (العروض وقوائم الأسعار،
     * من الخطة المتقدمة) تُسجَّل في المسار أ من خطة العمل، وعندها تنتقل إلى `tables` فيها.
     */
    val coreTables: Set<String> =
        setOf(
            "audit_log",
            "cart_drafts",
            "cash_transactions",
            "categories",
            "customer_addresses",
            "customer_discounts",
            "customer_groups",
            "customer_payment_allocations",
            "customer_payments",
            "customer_phones",
            "customers",
            "device_info",
            "expenses",
            "held_invoice_items",
            "held_invoices",
            "number_sequences",
            "order_items",
            "order_payments",
            "orders",
            "payment_types",
            "price_list_items",
            "price_lists",
            "product_addons",
            "product_attribute_values",
            "product_attributes",
            "product_variants",
            "products",
            "promotion_items",
            "promotions",
            "purchase_invoices",
            "purchase_items",
            "purchase_return_items",
            "purchase_return_transactions",
            "return_items",
            "return_transactions",
            "shifts",
            "stock_items",
            "stock_movements",
            "suppliers",
            "tax_rates",
            "unit_conversions",
            "users",
            "variant_attribute_values",
        )

    val modules: List<FeatureModule> =
        listOf(
            FeatureModule(
                FeatureId.RECIPES,
                FeatureTier.ADVANCED,
                section = FeatureSection.STOCK,
                tables = setOf("recipes", "variant_recipes", "order_item_ingredients"),
                permissions = setOf("RECIPES"),
                routes = setOf("recipe_bom"),
                sectors = setOf("RESTAURANT", "BAKERY"),
                sectorManaged = true,
            ),
            FeatureModule(
                FeatureId.BATCH_TRACKING,
                FeatureTier.BASIC,
                section = FeatureSection.STOCK,
                tables = setOf("stock_batches"),
                sectors = setOf("PHARMACY"),
                sectorManaged = true,
            ),
            FeatureModule(
                FeatureId.WEIGHT_SALES,
                FeatureTier.BASIC,
                section = FeatureSection.STOCK,
                sectors = setOf("SUPERMARKET"),
                sectorManaged = true,
            ),
            FeatureModule(FeatureId.SCALE_BARCODE, FeatureTier.BASIC, section = FeatureSection.STOCK),
            FeatureModule(
                FeatureId.STOCK_COUNT,
                FeatureTier.BASIC,
                section = FeatureSection.STOCK,
                tables = setOf("stock_counts", "stock_count_lines"),
            ),
            FeatureModule(FeatureId.REORDER, FeatureTier.BASIC, section = FeatureSection.STOCK),
            FeatureModule(FeatureId.NESTED_CATEGORIES, FeatureTier.BASIC, section = FeatureSection.STOCK),
            FeatureModule(
                FeatureId.MULTI_BARCODES,
                FeatureTier.BASIC,
                section = FeatureSection.STOCK,
                tables = setOf("product_barcodes"),
            ),
            FeatureModule(
                FeatureId.CREDIT_SALES,
                FeatureTier.BASIC,
                section = FeatureSection.CUSTOMERS,
                permissions = setOf("CREDIT_SALES"),
            ),
            FeatureModule(
                FeatureId.LOYALTY_POINTS,
                FeatureTier.BASIC,
                section = FeatureSection.CUSTOMERS,
                tables = setOf("loyalty_tiers"),
            ),
            FeatureModule(
                FeatureId.TABLE_NUMBERS,
                FeatureTier.ADVANCED,
                section = FeatureSection.TABLES,
                tables = setOf("table_claims"),
                sectors = setOf("RESTAURANT"),
                sectorManaged = true,
            ),
            FeatureModule(
                FeatureId.TABLE_MAP,
                FeatureTier.ADVANCED,
                setOf(FeatureId.TABLE_NUMBERS),
                section = FeatureSection.TABLES,
            ),
            FeatureModule(
                FeatureId.KITCHEN_BATCHES,
                FeatureTier.ADVANCED,
                section = FeatureSection.TABLES,
                sectors = setOf("RESTAURANT"),
                sectorManaged = true,
            ),
            FeatureModule(
                FeatureId.KITCHEN_DISPLAY,
                FeatureTier.ADVANCED,
                section = FeatureSection.TABLES,
                routes = setOf("kitchen_display"),
                sectors = setOf("RESTAURANT"),
                sectorManaged = true,
            ),
            FeatureModule(
                FeatureId.PRINT_STATIONS,
                FeatureTier.ADVANCED,
                section = FeatureSection.PRINTING,
                sectors = setOf("RESTAURANT"),
                sectorManaged = true,
            ),
            FeatureModule(
                FeatureId.A4_PRINTING,
                FeatureTier.ADVANCED,
                setOf(FeatureId.PRINT_STATIONS),
                section = FeatureSection.PRINTING,
            ),
            FeatureModule(FeatureId.WAREHOUSE_PRINTING, FeatureTier.ADVANCED, section = FeatureSection.PRINTING),
            FeatureModule(
                FeatureId.AUTO_DISCOVERY,
                FeatureTier.ADVANCED,
                setOf(FeatureId.PRINT_STATIONS),
                section = FeatureSection.PRINTING,
            ),
            FeatureModule(
                FeatureId.SYNC,
                FeatureTier.ADVANCED,
                section = FeatureSection.DATA,
                tables = setOf("sync_state", "sync_queue", "sync_peers", "sync_pending", "sync_outbox"),
            ),
            FeatureModule(FeatureId.AUTO_BACKUP, FeatureTier.ADVANCED, section = FeatureSection.DATA),
            FeatureModule(FeatureId.CALLER_ID, FeatureTier.ADVANCED, section = FeatureSection.CUSTOMERS),
        )
}
