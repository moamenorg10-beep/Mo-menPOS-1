package com.moamen.pos.sync

import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * أرصدة محلية ليس لها حركات في الدفاتر (نقاط أو رصيد مورد مستوردان من ملف). إعادة الحساب من الدفاتر
 * تمحوها، فتُلتقط الفروق قبل تطبيق الدفعة وتُضاف بعده. هذه الأرصدة تبقى على جهازها ولا تنتقل بالمزامنة.
 */
internal class SyncOpeningBalances(
    val customerPoints: Map<Long, Long>,
    val supplierBalances: Map<Long, Long>,
)

internal fun SyncMergeEngine.captureOpeningBalances(sqlite: SupportSQLiteDatabase): SyncOpeningBalances {
    val points =
        sqlite.rows("SELECT id, points FROM customers WHERE points > 0").mapNotNull { (id, stored) ->
            val extra = stored - derivedCustomerPoints(sqlite, id)
            if (extra > 0L) id to extra else null
        }
    val balances =
        sqlite.rows("SELECT id, balance FROM suppliers").mapNotNull { (id, stored) ->
            val extra = stored - derivedSupplierBalance(sqlite, id)
            if (extra != 0L) id to extra else null
        }
    return SyncOpeningBalances(points.toMap(), balances.toMap())
}

/** يُستدعى بعد إعادة الحساب، وللأرصدة التي أعيد حسابها فقط. */
internal fun restoreOpeningBalances(
    sqlite: SupportSQLiteDatabase,
    openings: SyncOpeningBalances,
    customerIds: Set<Long>,
    supplierIds: Set<Long>,
) {
    for (id in customerIds) {
        val extra = openings.customerPoints[id] ?: continue
        sqlite.execSQL("UPDATE customers SET points = points + ? WHERE id = ?", arrayOf<Any>(extra, id))
    }
    for (id in supplierIds) {
        val extra = openings.supplierBalances[id] ?: continue
        sqlite.execSQL("UPDATE suppliers SET balance = balance + ? WHERE id = ?", arrayOf<Any>(extra, id))
    }
}

private fun SupportSQLiteDatabase.rows(sql: String): List<Pair<Long, Long>> =
    query(sql).use { cursor ->
        buildList<Pair<Long, Long>> {
            while (cursor.moveToNext()) add(cursor.getLong(0) to cursor.getLong(1))
        }
    }
