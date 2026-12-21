package com.moamen.pos.data

/**
 * مشغّلا وردية `OPEN` الواحدة (المرحلة 3-ب). نُقلا من `AppDatabase` ليبقى ملفه تحت حد الأسطر؛ تستدعيهما
 * `AppDatabase.installTriggers`. `IF NOT EXISTS` فتُستدعى بأمان عند كل فتح.
 */
internal fun installShiftTriggers(db: androidx.sqlite.db.SupportSQLiteDatabase) {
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
