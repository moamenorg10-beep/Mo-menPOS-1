package com.moamen.pos.ui.screens.appsettings

/**
 * مساعدات بحث وإدخال شاشة الإعدادات العامة. دوال نقية (بدون Android) كي تُختبر مباشرة.
 */

/** توحيد النص للبحث: حروف صغيرة، دمج أشكال الألف والياء والتاء المربوطة، وحذف التشكيل والتطويل. */
internal fun normalizeSettingsSearchText(text: String): String {
    val sb = StringBuilder(text.length)
    for (ch in text.lowercase()) {
        when (ch) {
            'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
            'ى', 'ئ' -> sb.append('ي')
            'ة' -> sb.append('ه')
            'ؤ' -> sb.append('و')
            'ـ' -> Unit
            in '\u064B'..'\u065F' -> Unit
            '\u0670' -> Unit
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

/**
 * هل يطابق الاستعلام كلمات القسم؟ كل كلمة في الاستعلام يجب أن تظهر (كجزء من كلمة) بأي ترتيب.
 * كان البحث السابق يبحث عن الاستعلام كاملاً كنص متصل داخل سلسلة ثابتة، فلا يجد «خصم ضريبة» ولا «صوت» ولا «ولاء».
 */
internal fun matchesSettingsSearch(
    query: String,
    keywords: String,
): Boolean {
    val tokens =
        normalizeSettingsSearchText(query)
            .split(' ', '\t', '\n')
            .filter { it.isNotBlank() }
    if (tokens.isEmpty()) return true
    val haystack = normalizeSettingsSearchText(keywords)
    return tokens.all { haystack.contains(it) }
}

/**
 * ينقّي إدخال رقم عشري: يحوّل الأرقام العربية والفاصلة العربية/الإنجليزية إلى نقطة، ويحذف أي حرف آخر،
 * ويسمح بنقطة واحدة فقط وبعدد محدود من الخانات.
 */
internal fun sanitizeDecimalInput(
    raw: String,
    maxIntegerDigits: Int = 3,
    maxDecimals: Int = 2,
): String {
    val sb = StringBuilder()
    var seenDot = false
    var intDigits = 0
    var decDigits = 0
    for (c in raw) {
        val ch: Char =
            when (c) {
                in '٠'..'٩' -> '0' + (c - '٠')
                in '۰'..'۹' -> '0' + (c - '۰')
                '٫', ',', '،' -> '.'
                else -> c
            }
        if (ch in '0'..'9') {
            if (!seenDot) {
                if (intDigits < maxIntegerDigits) {
                    sb.append(ch)
                    intDigits++
                }
            } else if (decDigits < maxDecimals) {
                sb.append(ch)
                decDigits++
            }
        } else if (ch == '.' && !seenDot) {
            seenDot = true
            sb.append('.')
        }
    }
    return sb.toString()
}

/** ينقّي إدخال عدد صحيح موجب (يحوّل الأرقام العربية ويحذف غير الأرقام) بحد أقصى لعدد الخانات. */
internal fun sanitizeDigitsInput(
    raw: String,
    maxLength: Int = 3,
): String = sanitizeDecimalInput(raw, maxIntegerDigits = maxLength, maxDecimals = 0).replace(".", "")

/**
 * يحوّل نص نسبة الضريبة إلى قيمة صالحة بين 0 و100، أو null إذا كان النص فارغاً/غير رقمي.
 * (الإصدار السابق كان يحفظ 0% عند الفراغ، ويقبل NaN من نص مثل «NaN» فيفسد حساب الفاتورة.)
 */
internal fun parseVatPercentInput(text: String): Double? {
    val clean = sanitizeDecimalInput(text)
    if (clean.isEmpty() || clean == ".") return null
    val value = clean.toDoubleOrNull() ?: return null
    if (!value.isFinite()) return null
    return value.coerceIn(0.0, 100.0)
}

/** كلمات البحث لكل قسم: تشمل عناوين المفاتيح بداخله كي يجد البحث ما يعرضه القسم فعلاً. */
internal object AppSettingsKeywords {
    const val MAIN_CARDS =
        "رئيسية واجهة بطاقات شاشة البداية منتجات اصناف دليل مشتريات توريد عملاء حسابات موردين تجار " +
            "صندوق خزينة سيولة مصروفات تشغيل مخزون مواد خام تقارير استعلامات ارباح مرتجعات استرداد رسيبي وصفات شجرة bom"
    const val DRAWER =
        "قائمة جانبية sidebar drawer منتجات اصناف باركود وصفات bom تكلفة مرتجعات استرداد نسخ احتياطي استرجاع " +
            "بيانات اكسيل csv طابعات طابعة حرارية escpos بلوتوث ورديات وردية تقفيل كاشير z-report"
    const val POS =
        "كاشير نقطة بيع pos مبيعات خصم خصومات يدوي طاولة عميل اسم سداد سريع كاش quick cash " +
            "سطر جديد دمج تكرار المنتج كمية السلة طاولات ترابيزة رقم الطاولة دفع مجزأ تقسيم آجل اجل ديون دين ولاء نقاط تعليق معلقة فواتير سفري تيك اواي takeaway دليفري توصيل delivery " +
            "باركود ماسح مسح صوت اصوات مؤثرات سلة beep سالب نقص مخزون"
    const val RECIPES =
        "وصفات تركيبات bom recipes تكلفة ربح هامش خصم تلقائي مكونات مخزون نواقص شارة تنبيهات مواد خام صلاحية منتهية " +
            "تشغيلات دفعات batch fefo وزن موازين ميزان عشري weight تحويل وحدات وحدة مشتريات"
    const val TREASURY =
        "خزينة صندوق سيولة نقدية مصروفات رقابة مالية عهدة افتتاحية وردية بدء الزام ملاحظات سبب بيان"
    const val INVOICES =
        "طباعة ايصال نافذة معاينة فواتير فاتورة حرارية مشاركة فتح تلقائي بعد البيع محطات محطة طابعات متعددة اضافية مطبخ بار تحضير مخزن"
    const val IDENTITY =
        "هوية المنشأة اسم متجر محل نشاط تجاري مطعم عملة رمز جنيه ريال درهم دولار لوجو شعار صورة قطاع قالب نظام " +
            "store logo currency sector"
    const val BACKUP =
        "نسخ احتياطي تلقائي مجدول فتح خروج غلق اغلاق مسار مجلد فترة ساعة backup auto"
    const val SYNC =
        "مزامنة اجهزة متجر درايف جوجل drive google sync تفعيل تعطيل ايقاف"
    const val FACTORY =
        "تهيئة مصنع حذف مسح بيانات كامل حسابات جديد ضبط reset factory"
}
