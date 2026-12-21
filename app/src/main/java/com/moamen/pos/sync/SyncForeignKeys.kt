package com.moamen.pos.sync

/**
 * خريطة المفاتيح الأجنبية لكل جدول متزامن (مقتطعة من SyncPayloadConverter دون تغيير).
 */
internal val SYNC_FOREIGN_KEYS: Map<String, List<ForeignKeyDef>> =
    mapOf(
        // التصنيفات المتداخلة: الأب مرجع ذاتي اختياري؛ إن وصل الابن قبل أبيه ينتظر في sync_pending
        "categories" to
            listOf(
                ForeignKeyDef("parentId", "categories", "parentUuid", nullable = true),
            ),
        "stock_items" to
            listOf(
                ForeignKeyDef("supplierId", "suppliers", "supplierUuid", nullable = true),
            ),
        "products" to
            listOf(
                ForeignKeyDef("categoryId", "categories", "categoryUuid", nullable = true),
                ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = true),
                ForeignKeyDef("taxRateId", "tax_rates", "taxRateUuid", nullable = true),
            ),
        "product_attribute_values" to
            listOf(
                ForeignKeyDef("attributeId", "product_attributes", "attributeUuid", nullable = false),
            ),
        "product_variants" to
            listOf(
                ForeignKeyDef("productId", "products", "productUuid", nullable = false),
                ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = true),
                ForeignKeyDef("linkedStockItemId", "stock_items", "linkedStockItemUuid", nullable = true),
            ),
        "variant_attribute_values" to
            listOf(
                ForeignKeyDef("variantId", "product_variants", "variantUuid", nullable = false),
                ForeignKeyDef("valueId", "product_attribute_values", "valueUuid", nullable = false),
            ),
        "variant_recipes" to
            listOf(
                ForeignKeyDef("variantId", "product_variants", "variantUuid", nullable = false),
                ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = false),
            ),
        "product_addons" to
            listOf(
                ForeignKeyDef("linkedStockItemId", "stock_items", "linkedStockItemUuid", nullable = true),
            ),
        "recipes" to
            listOf(
                ForeignKeyDef("productId", "products", "productUuid", nullable = false),
                ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = false),
            ),
        "unit_conversions" to
            listOf(
                ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = false),
            ),
        "customers" to
            listOf(
                ForeignKeyDef("priceListId", "price_lists", "priceListUuid", nullable = true),
                ForeignKeyDef("groupId", "customer_groups", "groupUuid", nullable = true),
            ),
        "promotion_items" to
            listOf(
                ForeignKeyDef("promotionId", "promotions", "promotionUuid", nullable = false),
                ForeignKeyDef("productId", "products", "productUuid", nullable = true),
                ForeignKeyDef("categoryId", "categories", "categoryUuid", nullable = true),
            ),
        "customer_discounts" to
            listOf(
                ForeignKeyDef("customerId", "customers", "customerUuid", nullable = true),
                ForeignKeyDef("groupId", "customer_groups", "groupUuid", nullable = true),
                ForeignKeyDef("productId", "products", "productUuid", nullable = true),
                ForeignKeyDef("categoryId", "categories", "categoryUuid", nullable = true),
            ),
        "price_list_items" to
            listOf(
                ForeignKeyDef("priceListId", "price_lists", "priceListUuid", nullable = false),
                ForeignKeyDef("productId", "products", "productUuid", nullable = false),
            ),
        "order_payments" to
            listOf(
                ForeignKeyDef("orderId", "orders", "orderUuid", nullable = false),
                ForeignKeyDef("paymentTypeId", "payment_types", "paymentTypeUuid", nullable = true),
            ),
        "customer_payment_allocations" to
            listOf(
                ForeignKeyDef("customerPaymentId", "customer_payments", "customerPaymentUuid", nullable = false),
                ForeignKeyDef("orderId", "orders", "orderUuid", nullable = false),
            ),
        "product_barcodes" to
            listOf(
                ForeignKeyDef("productId", "products", "productUuid", nullable = false),
            ),
        "customer_phones" to
            listOf(
                ForeignKeyDef("customerId", "customers", "customerUuid", nullable = false),
            ),
        "customer_addresses" to
            listOf(
                ForeignKeyDef("customerId", "customers", "customerUuid", nullable = false),
            ),
        "stock_batches" to
            listOf(
                ForeignKeyDef("itemId", "stock_items", "stockItemUuid", nullable = false),
            ),
        "stock_movements" to
            listOf(
                ForeignKeyDef("itemId", "stock_items", "stockItemUuid", nullable = false),
                ForeignKeyDef("userId", "users", "userUuid", nullable = true),
            ),
        "orders" to
            listOf(
                ForeignKeyDef("customerId", "customers", "customerUuid", nullable = true),
                ForeignKeyDef("shiftId", "shifts", "shiftUuid", nullable = false),
                ForeignKeyDef("userId", "users", "userUuid", nullable = false),
                ForeignKeyDef("cancelledBy", "users", "cancelledByUuid", nullable = true),
            ),
        "order_items" to
            listOf(
                ForeignKeyDef("orderId", "orders", "orderUuid", nullable = false),
                ForeignKeyDef("productId", "products", "productUuid", nullable = false),
                ForeignKeyDef("variantId", "product_variants", "variantUuid", nullable = true),
                ForeignKeyDef("promotionId", "promotions", "promotionUuid", nullable = true),
            ),
        "order_item_ingredients" to
            listOf(
                ForeignKeyDef("orderItemId", "order_items", "orderItemUuid", nullable = false),
                ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = false),
            ),
        "purchase_invoices" to
            listOf(
                ForeignKeyDef("supplierId", "suppliers", "supplierUuid", nullable = false),
                ForeignKeyDef("cancelledBy", "users", "cancelledByUuid", nullable = true),
            ),
        "purchase_items" to
            listOf(
                ForeignKeyDef("purchaseInvoiceId", "purchase_invoices", "purchaseInvoiceUuid", nullable = false),
                ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = false),
            ),
        "return_transactions" to
            listOf(
                ForeignKeyDef("orderId", "orders", "orderUuid", nullable = false),
                ForeignKeyDef("shiftId", "shifts", "shiftUuid", nullable = false),
                ForeignKeyDef("userId", "users", "userUuid", nullable = false),
            ),
        "return_items" to
            listOf(
                ForeignKeyDef("returnTransactionId", "return_transactions", "returnTransactionUuid", nullable = false),
                ForeignKeyDef("productId", "products", "productUuid", nullable = false),
                ForeignKeyDef("orderItemId", "order_items", "orderItemUuid", nullable = true),
                ForeignKeyDef("variantId", "product_variants", "variantUuid", nullable = true),
            ),
        "purchase_return_transactions" to
            listOf(
                ForeignKeyDef("purchaseInvoiceId", "purchase_invoices", "purchaseInvoiceUuid", nullable = false),
                ForeignKeyDef("supplierId", "suppliers", "supplierUuid", nullable = false),
                ForeignKeyDef("shiftId", "shifts", "shiftUuid", nullable = true),
                ForeignKeyDef("userId", "users", "userUuid", nullable = false),
            ),
        "purchase_return_items" to
            listOf(
                ForeignKeyDef("purchaseReturnId", "purchase_return_transactions", "purchaseReturnUuid", nullable = false),
                ForeignKeyDef("purchaseItemId", "purchase_items", "purchaseItemUuid", nullable = true),
                ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = false),
            ),
        "expenses" to
            listOf(
                ForeignKeyDef("shiftId", "shifts", "shiftUuid", nullable = true),
                ForeignKeyDef("userId", "users", "userUuid", nullable = false),
                ForeignKeyDef("supplierId", "suppliers", "supplierUuid", nullable = true),
            ),
        "cash_transactions" to
            listOf(
                ForeignKeyDef("shiftId", "shifts", "shiftUuid", nullable = true),
                ForeignKeyDef("userId", "users", "userUuid", nullable = true),
            ),
        "customer_payments" to
            listOf(
                ForeignKeyDef("customerId", "customers", "customerUuid", nullable = false),
                ForeignKeyDef("shiftId", "shifts", "shiftUuid", nullable = true),
            ),
    )
