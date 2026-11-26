package com.moamen.pos.util

/**
 * مشفّر Code 128 (مجموعة B) بلا مكتبات خارجية. يكفي لأرقام الفواتير (حروف وأرقام وشرطة) وللباركودات الرقمية.
 * الجدول مطابق للمرجع الرسمي (107 نمط: 6 أرقام لكل رمز، 7 للختام) وتم التحقق منه ببرنامج مرجعي.
 */
object Code128 {
    private const val START_B = 104
    private const val STOP = 106
    private const val MODULES_PER_SYMBOL = 11
    private const val STOP_MODULES = 13
    private const val CHECKSUM_MOD = 103
    private const val FIRST_CHAR = 32
    private const val LAST_CHAR = 126

    // عرض كل شريط/فراغ بالتبادل بادئاً بشريط. الفهرس = قيمة الرمز.
    private val PATTERNS =
        arrayOf(
            "212222",
            "222122",
            "222221",
            "121223",
            "121322",
            "131222",
            "122213",
            "122312",
            "132212",
            "221213",
            "221312",
            "231212",
            "112232",
            "122132",
            "122231",
            "113222",
            "123122",
            "123221",
            "223211",
            "221132",
            "221231",
            "213212",
            "223112",
            "312131",
            "311222",
            "321122",
            "321221",
            "312212",
            "322112",
            "322211",
            "212123",
            "212321",
            "232121",
            "111323",
            "131123",
            "131321",
            "112313",
            "132113",
            "132311",
            "211313",
            "231113",
            "231311",
            "112133",
            "112331",
            "132131",
            "113123",
            "113321",
            "133121",
            "313121",
            "211331",
            "231131",
            "213113",
            "213311",
            "213131",
            "311123",
            "311321",
            "331121",
            "312113",
            "312311",
            "332111",
            "314111",
            "221411",
            "431111",
            "111224",
            "111422",
            "121124",
            "121421",
            "141122",
            "141221",
            "112214",
            "112412",
            "122114",
            "122411",
            "142112",
            "142211",
            "241211",
            "221114",
            "413111",
            "241112",
            "134111",
            "111242",
            "121142",
            "121241",
            "114212",
            "124112",
            "124211",
            "411212",
            "421112",
            "421211",
            "212141",
            "214121",
            "412121",
            "111143",
            "111341",
            "131141",
            "114113",
            "114311",
            "411113",
            "411311",
            "113141",
            "114131",
            "311141",
            "411131",
            "211412",
            "211214",
            "211232",
            "2331112",
        )

    /** هل النص قابل للترميز؟ (غير فارغ وكل حروفه ASCII مطبوعة). */
    fun isEncodable(text: String): Boolean = text.isNotEmpty() && text.all { it.code in FIRST_CHAR..LAST_CHAR }

    /** قيم الرموز: بداية، البيانات، المجموع الاختباري، الختام. */
    fun symbolValues(text: String): IntArray {
        require(isEncodable(text)) { "Text is not encodable as Code128-B" }
        val data = text.map { it.code - FIRST_CHAR }
        var sum = START_B
        data.forEachIndexed { i, v -> sum += (i + 1) * v }
        return (listOf(START_B) + data + listOf(sum % CHECKSUM_MOD, STOP)).toIntArray()
    }

    /** عدد الوحدات (modules) الكلي بدون المنطقة الهادئة. */
    fun moduleCount(text: String): Int = (text.length + 2) * MODULES_PER_SYMBOL + STOP_MODULES

    /** صفّ الوحدات: true = شريط أسود، false = فراغ. */
    fun modules(text: String): BooleanArray {
        val out = ArrayList<Boolean>(moduleCount(text))
        for (value in symbolValues(text)) {
            var bar = true
            for (ch in PATTERNS[value]) {
                repeat(ch - '0') { out.add(bar) }
                bar = !bar
            }
        }
        return out.toBooleanArray()
    }
}
