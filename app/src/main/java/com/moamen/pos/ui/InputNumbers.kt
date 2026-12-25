package com.moamen.pos.ui

import com.moamen.pos.domain.imports.ImportNumbers

/** قراءة رقم كتبه المستخدم: يقبل الأرقام العربية والفارسية و`٫`، ويرفض الملتبس مثل `1,000` والسالب. */
fun String.toInputDouble(): Double? = ImportNumbers.parse(this)?.toDouble()

/** حقل اختياري: الفارغ مقبول، وغير المقروء خطأ يمنع الحفظ. */
fun String.isInvalidNumber(): Boolean = isNotBlank() && toInputDouble() == null
