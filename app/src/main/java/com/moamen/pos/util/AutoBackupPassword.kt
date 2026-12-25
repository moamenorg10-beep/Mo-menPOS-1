package com.moamen.pos.util

import android.content.Context

/** كلمة مرور النسخ التلقائي. */
object AutoBackupPassword {
    private val secret = KeystoreSecret(prefsName = "auto_backup_secret", alias = "momen_auto_backup")

    fun isSet(context: Context): Boolean = secret.isSet(context)

    /** الفارغ يلغي التشفير. يعيد false إن تعذر الحفظ الآمن. */
    fun save(
        context: Context,
        password: String,
    ): Boolean = secret.save(context, password)

    /** null = لا توجد كلمة مرور. الفشل في قراءتها يرمي، فلا تُكتب نسخة صريحة بالخطأ. */
    fun load(context: Context): String? = secret.load(context)
}
