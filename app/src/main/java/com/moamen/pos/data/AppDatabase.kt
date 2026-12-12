package com.moamen.pos.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.moamen.pos.data.dao.CustomerContactsDao
import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.AuditLog
import com.moamen.pos.data.model.CartDraftRow
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.CustomerPhone
import com.moamen.pos.data.model.DbValues
import com.moamen.pos.data.model.DeviceInfo
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceItem
import com.moamen.pos.data.model.NumberSequence
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderItemIngredient
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductAttribute
import com.moamen.pos.data.model.ProductAttributeValue
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchaseReturnItem
import com.moamen.pos.data.model.PurchaseReturnTransaction
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.StockBatch
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.SyncChange
import com.moamen.pos.data.model.SyncOutbox
import com.moamen.pos.data.model.SyncPeer
import com.moamen.pos.data.model.SyncPending
import com.moamen.pos.data.model.SyncState
import com.moamen.pos.data.model.TaxRate
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.VariantAttributeValue
import com.moamen.pos.data.model.VariantRecipe

@Database(
    entities = [
        StockItem::class,
        StockMovement::class,
        StockBatch::class,
        Category::class,
        Product::class,
        ProductAttribute::class,
        ProductAttributeValue::class,
        ProductVariant::class,
        VariantAttributeValue::class,
        VariantRecipe::class,
        ProductAddon::class,
        Recipe::class,
        Order::class,
        OrderItem::class,
        PurchaseInvoice::class,
        PurchaseItem::class,
        ReturnTransaction::class,
        ReturnItem::class,
        Expense::class,
        CashTransaction::class,
        Customer::class,
        Supplier::class,
        Shift::class,
        User::class,
        HeldInvoice::class,
        HeldInvoiceItem::class,
        CartDraftRow::class,
        OrderItemIngredient::class,
        UnitConversion::class,
        CustomerPayment::class,
        CustomerPhone::class,
        CustomerAddress::class,
        DeviceInfo::class,
        NumberSequence::class,
        // المرحلة 5
        PurchaseReturnTransaction::class,
        PurchaseReturnItem::class,
        AuditLog::class,
        SyncState::class,
        SyncChange::class,
        SyncPeer::class,
        SyncPending::class,
        SyncOutbox::class,
        TaxRate::class,
    ],
    version = 2,
    // يُحفظ مخطط القاعدة في app/schemas (room.schemaLocation في app/build.gradle.kts)
    // ويُثبَّت في Git عند إغلاق المخطط (المرحلة 8 من خطة قاعدة البيانات).
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun posDao(): PosDao

    abstract fun customerContactsDao(): CustomerContactsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private const val DATABASE_NAME = "micropos_database"

        /**
         * البانٍ الوحيد للقاعدة: كل إعداداتها (الاسم والـ Callback) في مكان واحد.
         * لا يوجد fallbackToDestructiveMigration عمداً: أي تغيير في المخطط
         * يتطلب مسح بيانات الجهاز (انظر README) أو Migration بعد إغلاق المخطط.
         */
        private fun build(context: Context): AppDatabase =
            Room
                .databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME,
                ).addMigrations(MIGRATION_1_2)
                .addCallback(DatabaseCallback())
                .build()

        /**
         * مشغّلات SQLite التي لا يستطيع Room التعبير عنها بالتوصيفات (المرحلة 3-ب):
         * وردية `OPEN` واحدة فقط. Room لا يدعم الفهرس الجزئي (`WHERE status = 'OPEN'`)، والمشغّل
         * يفرضها على مستوى القاعدة حتى لو تجاوز أحدهم كود `startShiftTransaction`.
         *
         * `IF NOT EXISTS` فتُستدعى بأمان عند كل فتح. المشغّلات ليست جزءاً من تحقق مخطط Room
         * (identity hash)، فلا تغيّر البصمة. تُستدعى من [DatabaseCallback] (onCreate وonOpen)،
         * وتستدعيها الاختبارات التي تبني قاعدة في الذاكرة بلا الـ Callback.
         *
         * `id IS NOT NEW.id` (لا `<>`): في BEFORE INSERT قد يكون NEW.id فارغاً، و`<>` مع NULL لا تطابق.
         */
        fun installTriggers(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("PRAGMA recursive_triggers = OFF")
            installShiftTriggers(db)
            installSyncTriggers(db)
            installSyncQueueTriggers(db)
            installHlcTriggers(db)
            installValueTriggers(db)
        }

        private fun installSyncQueueTriggers(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            val isSyncEligible =
                """
                COALESCE((SELECT storeId FROM device_info WHERE id = 1), '') != ''
                AND COALESCE((SELECT applyingRemote FROM device_info WHERE id = 1), 0) = 0
                """.trimIndent()

            for (table in SyncPolicy.syncedTables) {
                // لا يُلتقط تحديث صيانة داخلي (hlc/updatedAt فقط) أجرته مشغّلاتنا نفسها، وإلا تكرر كل إدراج
                // (UPDATE ثم INSERT) وكل تعديل (UPDATE مرتين). انظر [bookkeepingOnlyUpdateGuard].
                val updateCondition = "$isSyncEligible\n                AND ${bookkeepingOnlyUpdateGuard(db, table)}"

                db.execSQL(
                    """
                    CREATE TRIGGER IF NOT EXISTS trg_${table}_sync_insert
                    AFTER INSERT ON $table
                    WHEN $isSyncEligible
                    BEGIN
                        INSERT INTO sync_queue (tableName, rowUuid, operation, createdAt, attempts, lastError)
                        VALUES ('$table', NEW.uuid, 'INSERT', CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER), 0, NULL);
                    END
                    """.trimIndent(),
                )
                // DROP أولاً: قواعد الأجهزة الموجودة تحمل التعريف القديم و`IF NOT EXISTS` كان سيُبقيه.
                db.execSQL("DROP TRIGGER IF EXISTS trg_${table}_sync_update")
                db.execSQL(
                    """
                    CREATE TRIGGER IF NOT EXISTS trg_${table}_sync_update
                    AFTER UPDATE ON $table
                    WHEN $updateCondition
                    BEGIN
                        INSERT INTO sync_queue (tableName, rowUuid, operation, createdAt, attempts, lastError)
                        VALUES ('$table', NEW.uuid, 'UPDATE', CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER), 0, NULL);
                    END
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TRIGGER IF NOT EXISTS trg_${table}_sync_delete
                    AFTER DELETE ON $table
                    WHEN $isSyncEligible
                    BEGIN
                        INSERT INTO sync_queue (tableName, rowUuid, operation, createdAt, attempts, lastError)
                        VALUES ('$table', OLD.uuid, 'DELETE', CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER), 0, NULL);
                    END
                    """.trimIndent(),
                )
            }
        }

        /**
         * شرط (لمشغّل `sync_update`) يستبعد تحديثات الصيانة الداخلية فقط.
         *
         * مشغّلا `hlc_insert` و`touch_updatedAt` ينفّذان `UPDATE` على الصف نفسه لضبط `hlc`/`updatedAt`،
         * فيُطلق ذلك `sync_update` من جديد (بما أن `recursive_triggers` معطّل لا يمنع إطلاق مشغّل آخر).
         * التحديث الداخلي يُعرَّف بأنه: عمود العلامة تغيّر **وكل الأعمدة الأخرى** (عدا `hlc`/`updatedAt`) لم تتغير.
         *  - جدول فيه `hlc`: العلامة هي `hlc` (فتبقى تحديثات `updatedAt` وحدها، مثل لمس الأب من الأبناء، ملتقطة).
         *  - جدول بلا `hlc`: العلامة هي `updatedAt`.
         * أي تعديل حقيقي في عمود بيانات يُلتقط دائماً حتى لو جاء بـ `hlc` قديم من كائن لم يُحدَّث.
         */
        private fun bookkeepingOnlyUpdateGuard(
            db: androidx.sqlite.db.SupportSQLiteDatabase,
            table: String,
        ): String {
            val columns = mutableListOf<String>()
            db.query("PRAGMA table_info($table)").use { c ->
                val nameIdx = c.getColumnIndexOrThrow("name")
                while (c.moveToNext()) columns.add(c.getString(nameIdx))
            }
            val marker =
                when {
                    "hlc" in columns -> "hlc"
                    "updatedAt" in columns -> "updatedAt"
                    else -> return "1"
                }
            val others = columns.filter { it != "hlc" && it != "updatedAt" }
            if (others.isEmpty()) return "1"
            val othersUnchanged = others.joinToString(" AND ") { "NEW.\"$it\" IS OLD.\"$it\"" }
            return "NOT (NEW.\"$marker\" IS NOT OLD.\"$marker\" AND $othersUnchanged)"
        }

        private fun installHlcTriggers(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            val hlcTables = listOf("products", "categories", "customers", "suppliers", "stock_items", "users", "product_variants", "shifts")
            for (table in hlcTables) {
                db.execSQL(
                    """
                    CREATE TRIGGER IF NOT EXISTS trg_${table}_hlc_insert
                    AFTER INSERT ON $table
                    WHEN COALESCE((SELECT applyingRemote FROM device_info WHERE id = 1), 0) = 0
                        AND NEW.hlc = 0
                        AND EXISTS (SELECT 1 FROM device_info WHERE id = 1)
                    BEGIN
                        UPDATE device_info
                        SET hlcLast = MAX(COALESCE(hlcLast, 0) + 1, (CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) + COALESCE(clockOffsetMs, 0)) * 65536)
                        WHERE id = 1;

                        UPDATE $table
                        SET hlc = COALESCE((SELECT hlcLast FROM device_info WHERE id = 1), 0)
                        WHERE id = NEW.id;
                    END
                    """.trimIndent(),
                )
            }

            // أبناء يلمسون آباءهم لتحديث HLC الأب
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_recipes_touch_parent_insert AFTER INSERT ON recipes
                BEGIN UPDATE products SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) WHERE id = NEW.productId; END
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_recipes_touch_parent_update AFTER UPDATE ON recipes
                BEGIN UPDATE products SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) WHERE id = NEW.productId; END
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_recipes_touch_parent_delete AFTER DELETE ON recipes
                BEGIN UPDATE products SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) WHERE id = OLD.productId; END
                """.trimIndent(),
            )

            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_variant_recipes_touch_parent_insert AFTER INSERT ON variant_recipes
                BEGIN UPDATE product_variants SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) WHERE id = NEW.variantId; END
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_variant_recipes_touch_parent_update AFTER UPDATE ON variant_recipes
                BEGIN UPDATE product_variants SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) WHERE id = NEW.variantId; END
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_variant_recipes_touch_parent_delete AFTER DELETE ON variant_recipes
                BEGIN UPDATE product_variants SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) WHERE id = OLD.variantId; END
                """.trimIndent(),
            )

            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_customer_phones_touch_parent_insert AFTER INSERT ON customer_phones
                BEGIN UPDATE customers SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) WHERE id = NEW.customerId; END
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_customer_phones_touch_parent_update AFTER UPDATE ON customer_phones
                BEGIN UPDATE customers SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) WHERE id = NEW.customerId; END
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_customer_phones_touch_parent_delete AFTER DELETE ON customer_phones
                BEGIN UPDATE customers SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) WHERE id = OLD.customerId; END
                """.trimIndent(),
            )

            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_customer_addresses_touch_parent_insert AFTER INSERT ON customer_addresses
                BEGIN UPDATE customers SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) WHERE id = NEW.customerId; END
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_customer_addresses_touch_parent_update AFTER UPDATE ON customer_addresses
                BEGIN UPDATE customers SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) WHERE id = NEW.customerId; END
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_customer_addresses_touch_parent_delete AFTER DELETE ON customer_addresses
                BEGIN UPDATE customers SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) WHERE id = OLD.customerId; END
                """.trimIndent(),
            )
        }

        /**
         * مشغّلات المرحلة 6 (تُنشأ في نفس [installTriggers]): بديل `CHECK` الذي لا يدعمه Room في `@Entity`.
         *
         * تُبنى كلها من [DbValues] (مصدر واحد مشترك مع الكود والاختبارات):
         *  - **حالات وأنواع**: `status` و`paymentMethod` و`orderType` و`discountType` و`paymentType` و`paymentStatus`
         *    و`type`/`category` للكاش و`role` ← القيمة خارج المجموعة المسموحة تُرفض.
         *  - **كميات**: أكبر من صفر. **مبالغ**: صفر أو أكبر.
         *
         * مشغّل INSERT ومشغّل UPDATE لكل جدول (رسالة الخطأ `invalid_value:<table>.<column>` تحدد العمود).
         * `IF NOT EXISTS` فتُستدعى بأمان عند كل فتح، وليست جزءاً من بصمة مخطط Room.
         *
         * ملاحظة: لا تُحمى بها الجداول التي لا تمر بالـ Callback (قواعد الذاكرة في الاختبارات القديمة).
         */
        internal fun installValueTriggers(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            for ((table, body) in valueTriggerBodies()) {
                for (event in listOf("INSERT", "UPDATE")) {
                    db.execSQL(
                        "CREATE TRIGGER IF NOT EXISTS trg_${table}_values_${event.lowercase()} " +
                            "BEFORE $event ON $table BEGIN\n$body\nEND",
                    )
                }
            }
        }

        /** جسم مشغّل كل جدول: عبارات `SELECT RAISE(ABORT, ...) WHERE <شرط المخالفة>` متتالية. (للاختبار أيضاً) */
        internal fun valueTriggerBodies(): Map<String, String> {
            val statements = LinkedHashMap<String, MutableList<String>>()

            fun add(
                table: String,
                column: String,
                violation: String,
            ) {
                statements
                    .getOrPut(table) { mutableListOf() }
                    .add("SELECT RAISE(ABORT, 'invalid_value:$table.$column') WHERE $violation;")
            }
            for (r in DbValues.ENUM_RULES) {
                val list = r.allowed.joinToString(",") { "'" + it.replace("'", "''") + "'" }
                add(r.table, r.column, "NEW.${r.column} NOT IN ($list)")
            }
            for (r in DbValues.POSITIVE_RULES) add(r.table, r.column, "NEW.${r.column} <= 0")
            for (r in DbValues.NON_NEGATIVE_RULES) add(r.table, r.column, "NEW.${r.column} < 0")
            return statements.mapValues { it.value.joinToString("\n") }
        }

        /**
         * مشغّلات المرحلة 5 (تُنشأ في نفس [installTriggers]):
         * 1. `updatedAt` (5-ج/5-د): بعد أي UPDATE على الجداول الستة في [SyncPolicy.updatedAtTables] لم يضبط
         *    عمود `updatedAt` صراحةً، يُحدَّث إلى الآن. أُخذ بمشغّل لا بطبقة Repository لأن التعديلات تمر
         *    أيضاً باستعلامات UPDATE خام (أرصدة المخزون والعملاء) ولا يحمي من نسيانها إلا القاعدة نفسها.
         *    (يعتمد على أن `recursive_triggers` معطّل، وهو الافتراضي.)
         * 2. `uuid` ثابت (5-د): أي محاولة لتغيير uuid صف موجود تُعاد فوراً لقيمته القديمة
         *    (مثلاً كائن أُنشئ من جديد بنفس id بدل copy()).
         */
        private fun installSyncTriggers(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            val hlcTables = setOf("products", "categories", "customers", "suppliers", "stock_items", "users", "product_variants", "shifts")
            for (table in SyncPolicy.updatedAtTables) {
                val pkCondition = if (table == "variant_attribute_values") "variantId = NEW.variantId AND valueId = NEW.valueId" else "id = NEW.id"
                if (table in hlcTables) {
                    db.execSQL(
                        """
                        CREATE TRIGGER IF NOT EXISTS trg_${table}_touch_updatedAt
                        AFTER UPDATE ON $table
                        WHEN NEW.updatedAt IS OLD.updatedAt AND NEW.hlc IS OLD.hlc
                        BEGIN
                            UPDATE device_info
                            SET hlcLast = MAX(COALESCE(hlcLast, 0) + 1, (CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER) + COALESCE(clockOffsetMs, 0)) * 65536)
                            WHERE id = 1;

                            UPDATE $table
                            SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER),
                                hlc = CASE WHEN COALESCE((SELECT applyingRemote FROM device_info WHERE id = 1), 0) = 0
                                           THEN COALESCE((SELECT hlcLast FROM device_info WHERE id = 1), NEW.hlc)
                                           ELSE NEW.hlc END
                            WHERE $pkCondition;
                        END
                        """.trimIndent(),
                    )
                } else {
                    db.execSQL(
                        """
                        CREATE TRIGGER IF NOT EXISTS trg_${table}_touch_updatedAt
                        AFTER UPDATE ON $table
                        WHEN NEW.updatedAt IS OLD.updatedAt
                        BEGIN
                            UPDATE $table
                            SET updatedAt = CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER)
                            WHERE $pkCondition;
                        END
                        """.trimIndent(),
                    )
                }
            }
            val uuidTables = SyncPolicy.syncedTables + listOf("purchase_return_transactions", "purchase_return_items")
            for (table in uuidTables.distinct()) {
                val pkCondition = if (table == "variant_attribute_values") "variantId = NEW.variantId AND valueId = NEW.valueId" else "id = NEW.id"
                db.execSQL(
                    """
                    CREATE TRIGGER IF NOT EXISTS trg_${table}_uuid_immutable
                    AFTER UPDATE OF uuid ON $table
                    WHEN NEW.uuid <> OLD.uuid
                    BEGIN
                        UPDATE $table SET uuid = OLD.uuid WHERE $pkCondition;
                    END
                    """.trimIndent(),
                )
            }
        }

        private fun installShiftTriggers(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_shifts_single_open_insert
                BEFORE INSERT ON shifts
                WHEN NEW.status = 'OPEN'
                    AND EXISTS (SELECT 1 FROM shifts WHERE status = 'OPEN' AND id IS NOT NEW.id)
                BEGIN
                    SELECT RAISE(ABORT, 'only_one_open_shift');
                END
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_shifts_single_open_update
                BEFORE UPDATE OF status ON shifts
                WHEN NEW.status = 'OPEN'
                    AND EXISTS (SELECT 1 FROM shifts WHERE status = 'OPEN' AND id IS NOT NEW.id)
                BEGIN
                    SELECT RAISE(ABORT, 'only_one_open_shift');
                END
                """.trimIndent(),
            )
        }

        fun getDatabase(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context).also { INSTANCE = it }
            }

        /**
         * للاختبارات فقط: تعيد النسخة المشتركة نفسها إن وُجدت (التي أنشأها الـ ViewModel)،
         * وإلا تبنيها بنفس إعدادات getDatabase تماماً. لا تُستدعى من كود التطبيق.
         */
        fun getDatabaseSync(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context).also { INSTANCE = it }
            }
    }

    private class DatabaseCallback : RoomDatabase.Callback() {
        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            super.onCreate(db)
            AppDatabase.installTriggers(db)
            // لا يُنشأ مستخدم افتراضي (admin/admin123) إطلاقاً.
            // عند أول تشغيل لا يوجد مستخدمون، فتظهر بطاقة "إعداد حساب المدير" في LoginScreen
            // ويُنشأ المدير بكلمة مرور يختارها المالك عبر PosViewModel.createInitialAdmin.
            // لا فئات افتراضية: المنتج بلا فئة يُخزَّن بـ categoryId = NULL ويظهر في "الكل" فقط.
            // هوية الجهاز (device_info) وعدّادات الترقيم تُنشأ كسولاً عند أول رقم (NumberingDao.nextNumber).
        }

        override fun onOpen(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            super.onOpen(db)
            AppDatabase.installTriggers(db)
        }
    }
}
