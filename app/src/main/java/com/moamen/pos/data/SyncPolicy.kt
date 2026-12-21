package com.moamen.pos.data

/**
 * سياسة المزامنة (المرحلة 5-د): تحديد ما يُزامَن وما لا يُزامَن، واستراتيجية حل التعارض لكل نوع.
 * **قرارات وبيانات وصفية فقط**؛ لا محرك مزامنة هنا. يحرس اتساقها مع المخطط الفعلي
 * `Phase5AuditAndSyncReadinessTest` (كل جدول مصنَّف، وكل جدول متزامن فيه `uuid` فريد و`deletedAt`).
 *
 * القرارات المعتمدة (خطة قاعدة البيانات، 5-د):
 * - الفرع يعمل **بدون إنترنت ويزامن لاحقاً**: لذلك الترقيم المحلي برمز الجهاز.
 * - الـ FK تبقى على المفتاح الرقمي المحلي؛ طبقة المزامنة وحدها تحوّل بين `uuid` والرقم المحلي.
 * - الحركات المالية لا تُعدَّل بعد إنشائها فلا تعارض عليها؛ الأرصدة تُحسب من الحركات ولا تُزامَن كقيم.
 */
object SyncPolicy {
    enum class Scope {
        /** يُزامَن (له uuid وdeletedAt). */
        SYNCED,

        /** محلي فقط بقرار (الفواتير المعلّقة، إعدادات الجهاز). */
        LOCAL_ONLY,

        /** غير مصنَّف بعد: جدول فرعي تابع لجدول متزامن بلا uuid. **قرار مفتوح**. */
        UNDECIDED,
    }

    enum class Conflict {
        /** بيانات مرجعية (منتج، عميل، مورد...): آخر تعديل (`updatedAt`) يفوز. */
        LAST_WRITE_WINS,

        /** حركات مالية: لا تُعدَّل بعد الإنشاء، فلا تعارض (تُدرج فقط). */
        IMMUTABLE_AFTER_CREATE,

        /** مستندات رئيسية: الحقول المالية ثابتة، والحالة/الإلغاء فقط تتغير (أقدم `cancelledAt` يفوز، والإلغاء نهائي). */
        STATUS_ONLY_CHANGES,

        /** الوردية: الجهاز الذي فتحها يعدّلها فقط، والجهاز الآخر يستبدل نسخته بآخر لقطة (REMOTE_OPEN). */
        OWNER_WINS,

        /** لا مزامنة. */
        NONE,
    }

    data class TablePolicy(
        val scope: Scope,
        val conflict: Conflict,
    )

    private val synced = Scope.SYNCED

    /** كل جدول في قاعدة البيانات مع سياسته. أي جدول جديد يجب أن يُضاف هنا (يفرضه الاختبار). */
    val tables: Map<String, TablePolicy> =
        linkedMapOf(
            // رئيسية: الحقول المالية لا تتغير بعد الإنشاء، والحالة والإلغاء فقط
            "orders" to TablePolicy(synced, Conflict.STATUS_ONLY_CHANGES),
            "purchase_invoices" to TablePolicy(synced, Conflict.STATUS_ONLY_CHANGES),
            "shifts" to TablePolicy(synced, Conflict.OWNER_WINS), // الوردية تتبع مالكها (REMOTE_OPEN للأجهزة الأخرى)
            // حركات مالية: لا تُعدَّل
            "return_transactions" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            "purchase_return_transactions" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            "expenses" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            "cash_transactions" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            "customer_payments" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            "stock_movements" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            "stock_batches" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            // بنود تتبع رأسها
            "order_items" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            "purchase_items" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            "return_items" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            "purchase_return_items" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            // مرجعية: آخر تعديل يفوز
            "products" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "categories" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "customers" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "suppliers" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "stock_items" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "users" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "product_variants" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            // محلية بقرار
            "held_invoices" to TablePolicy(Scope.LOCAL_ONLY, Conflict.NONE),
            "held_invoice_items" to TablePolicy(Scope.LOCAL_ONLY, Conflict.NONE),
            "cart_drafts" to TablePolicy(Scope.LOCAL_ONLY, Conflict.NONE),
            "device_info" to TablePolicy(Scope.LOCAL_ONLY, Conflict.NONE),
            "number_sequences" to TablePolicy(Scope.LOCAL_ONLY, Conflict.NONE),
            "sync_state" to TablePolicy(Scope.LOCAL_ONLY, Conflict.NONE),
            "sync_queue" to TablePolicy(Scope.LOCAL_ONLY, Conflict.NONE),
            // سجل التدقيق: محلي لكل جهاز في هذه المرحلة (له uuid احتياطاً)
            "audit_log" to TablePolicy(Scope.LOCAL_ONLY, Conflict.NONE),
            "sync_peers" to TablePolicy(Scope.LOCAL_ONLY, Conflict.NONE),
            "sync_pending" to TablePolicy(Scope.LOCAL_ONLY, Conflict.NONE),
            "sync_outbox" to TablePolicy(Scope.LOCAL_ONLY, Conflict.NONE),
            // مستندات الجرد محلية: اعتمادها يُنتج حركات ADJUSTMENT تُزامَن، ومنع تعارض الاعتماد على جهازين (خطة Aronium 5أ)
            "stock_counts" to TablePolicy(Scope.LOCAL_ONLY, Conflict.NONE),
            "stock_count_lines" to TablePolicy(Scope.LOCAL_ONLY, Conflict.NONE),
            // جداول فرعية أصبحت متزامنة (المرحلة 1 من خطة المزامنة)
            "product_attributes" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "product_attribute_values" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "variant_attribute_values" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "variant_recipes" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "product_addons" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "recipes" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "order_item_ingredients" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            "unit_conversions" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "product_barcodes" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "tax_rates" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "customer_phones" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "customer_addresses" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            // خطة Aronium، المرحلة 3: التسعير. مرجعية فآخر تعديل يفوز.
            "promotions" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "promotion_items" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "customer_discounts" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "price_lists" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "price_list_items" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            // المرحلة 4: أنواع الدفع مرجعية، ودفعات الفاتورة وتوزيع السداد حركات مالية لا تُعدَّل بعد إنشائها
            "payment_types" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "order_payments" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            "customer_payment_allocations" to TablePolicy(synced, Conflict.IMMUTABLE_AFTER_CREATE),
            // المرحلة 7: المجموعات ومستويات الولاء
            "customer_groups" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            "loyalty_tiers" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
            // المرحلة 9: حجز الطاولة (الخيار أ). آخر تعديل يفوز مؤقتاً؛ الحسم الفعلي بين جهازين يُصمَّم في المرحلة 9.
            "table_claims" to TablePolicy(synced, Conflict.LAST_WRITE_WINS),
        )

    /** الجداول المتزامنة (كلها تحمل `uuid` فريداً و`deletedAt`). */
    val syncedTables: List<String> = tables.filterValues { it.scope == Scope.SYNCED }.keys.toList()

    /** جداول تُعاد أسماؤها إلى `updatedAt` تلقائياً عند أي تعديل (مشغّل في [AppDatabase.installTriggers]). */
    val updatedAtTables: List<String> =
        listOf(
            "orders",
            "purchase_invoices",
            "products",
            "customers",
            "suppliers",
            "stock_items",
            "categories",
            "users",
            "product_variants",
            "shifts",
            "product_attributes",
            "product_attribute_values",
            "variant_attribute_values",
            "variant_recipes",
            "product_addons",
            "recipes",
            "unit_conversions",
            "product_barcodes",
            "tax_rates",
            "customer_phones",
            "customer_addresses",
            "promotions",
            "promotion_items",
            "customer_discounts",
            "price_lists",
            "price_list_items",
            "payment_types",
            "customer_groups",
            "loyalty_tiers",
            "table_claims",
        )

    /**
     * أعمدة **مشتقة** من الحركات: لا تُزامَن كقيم مخزّنة بل تُعاد حسابها من الحركات بعد الدمج،
     * وإلا سيطغى آخر كاتب على تعديلات جهاز آخر (مثلاً بيعان متزامنان يخصمان من نفس الرصيد).
     */
    val derivedColumns: Set<String> =
        setOf(
            "customers.creditBalance",
            "customers.points",
            "customers.totalOrders",
            "suppliers.balance",
            "stock_items.stockQuantity",
            "stock_batches.qtyRemaining",
        )
}
