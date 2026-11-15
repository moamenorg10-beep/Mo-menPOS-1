package com.moamen.pos.data

import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * فحص سلامة قاعدة البيانات بعد الاستعادة (المرحلة 4.4): `PRAGMA integrity_check` (تلف الملف/الفهارس)
 * و`PRAGMA foreign_key_check` (صفوف يتيمة). القائمة الفارغة = القاعدة سليمة.
 */
object DatabaseIntegrity {
    private const val MAX_REPORTED = 20

    fun problems(db: SupportSQLiteDatabase): List<String> {
        val found = mutableListOf<String>()
        db.query("PRAGMA integrity_check").use { c ->
            while (c.moveToNext() && found.size < MAX_REPORTED) {
                val line = c.getString(0)
                if (line != "ok") found += "integrity_check: $line"
            }
        }
        db.query("PRAGMA foreign_key_check").use { c ->
            // الأعمدة: table, rowid, parent, fkid
            while (c.moveToNext() && found.size < MAX_REPORTED) {
                found += "foreign_key_check: ${c.getString(0)} rowid=${c.getLong(1)} -> ${c.getString(2)}"
            }
        }
        return found
    }
}
