package com.moamen.pos.util

import android.content.Context
import java.io.File
import java.io.IOException
import java.util.Locale

/**
 * نسخة تلقائية من الحالة الحالية قبل أي استعادة (المرحلة 4.4). تُحفظ في التخزين الداخلي الخاص بالتطبيق
 * (`filesDir/pre_restore_backups`) ويُبقى آخر [KEEP] نسخ فقط، فإن فشلت الاستعادة أو فحص التكامل يبقى للمالك ما يرجع إليه.
 * الكتابة ذرّية (ملف مؤقت ثم إعادة تسمية) فلا تبقى نسخة مبتورة.
 */
object PreRestoreBackup {
    const val DIR_NAME = "pre_restore_backups"
    const val KEEP = 3
    private const val PREFIX = "pre_restore_"
    private const val SUFFIX = ".json"

    fun save(
        context: Context,
        json: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): File = save(File(context.filesDir, DIR_NAME), json, nowMillis)

    internal fun save(
        dir: File,
        json: String,
        nowMillis: Long,
    ): File {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("cannot create $dir")
        val stamp = AppDateFormatter("yyyyMMdd_HHmmss", Locale.US).format(nowMillis)
        val target = File(dir, "$PREFIX$stamp$SUFFIX")
        val temp = File(dir, "${target.name}.tmp")
        temp.writeText(json, Charsets.UTF_8)
        if (!temp.renameTo(target)) {
            temp.delete()
            throw IOException("cannot finalize ${target.name}")
        }
        prune(dir)
        return target
    }

    internal fun prune(
        dir: File,
        keep: Int = KEEP,
    ) {
        dir
            .listFiles { f -> f.isFile && f.name.startsWith(PREFIX) && f.name.endsWith(SUFFIX) }
            ?.sortedByDescending { it.name }
            ?.drop(keep)
            ?.forEach { it.delete() }
    }
}
