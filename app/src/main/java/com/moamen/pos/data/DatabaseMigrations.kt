package com.moamen.pos.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * النسخة 2: عمود `products.scalePlu` (رمز المنتج في باركود الميزان، المرحلة 5د) وفهرسه.
 * عمود اختياري بلا قيمة افتراضية فالصفوف القائمة تبقى كما هي (null = لا يُباع بالميزان).
 */
val MIGRATION_1_2 =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE products ADD COLUMN scalePlu TEXT")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_products_scalePlu ON products (scalePlu)")
        }
    }
