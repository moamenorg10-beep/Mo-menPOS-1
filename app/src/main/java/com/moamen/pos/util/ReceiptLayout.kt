package com.moamen.pos.util

/**
 * مصدر واحد لتنسيق أسطر الإيصالات (فاتورة العميل، معاينتها، بون المطبخ، المرتجع، المشتريات).
 *
 * كل الدوال هنا نقية (بدون Android) وبتضمن:
 *  - الاسم الطويل بيتقسم على كذا سطر بالكلمات بدل ما يتقطع.
 *  - كل سطر ناتج طوله لا يتعدى عرض الورق المطلوب.
 *  - اسم المتغير (variantName) بيظهر بجانب اسم الصنف في كل مكان بنفس الطريقة.
 *
 * ملحوظة للطباعة الحرارية: ArabicEscPosHelper بيعكس ترتيب الكلمات "في كل سطر على حدة"،
 * عشان كده لازم كل عنصر من القوائم الناتجة هنا يتكتب للطابعة في writeLine لوحده.
 */
object ReceiptLayout {
    /** الحرف المستخدم للخط الفاصل بين بنود الفاتورة (غيّره لـ "." لو عايز نقط). */
    const val ITEM_SEPARATOR_CHAR = '-'

    private const val MIN_NAME_WIDTH = 4
    private const val QTY_COLUMN = 6
    private const val PRICE_COLUMN = 9

    /** اسم الصنف ومعاه المتغير بجانبه. لو مفيش متغير يرجع الاسم فقط. */
    fun itemTitle(
        productName: String,
        variantName: String,
    ): String {
        val variant = variantName.trim()
        return if (variant.isEmpty()) productName.trim() else "${productName.trim()} $variant"
    }

    /** خط فاصل بين البنود طوله بالظبط عرض الورق. */
    fun itemSeparator(totalChars: Int): String = ITEM_SEPARATOR_CHAR.toString().repeat(totalChars)

    /**
     * يقسّم [text] على أسطر عرض كل سطر فيها [width] حرف كحد أقصى، بالكلمات.
     * الكلمة الأطول من [width] بتتقسم بالحرف. بيرجع سطر فاضي واحد على الأقل.
     */
    fun wrap(
        text: String,
        width: Int,
    ): List<String> {
        val maxWidth = width.coerceAtLeast(1)
        val lines = mutableListOf<String>()
        var current = ""
        for (word in text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }) {
            var rest = word
            while (rest.length > maxWidth) {
                if (current.isNotEmpty()) {
                    lines.add(current)
                    current = ""
                }
                lines.add(rest.take(maxWidth))
                rest = rest.drop(maxWidth)
            }
            current =
                when {
                    current.isEmpty() -> {
                        rest
                    }

                    current.length + 1 + rest.length <= maxWidth -> {
                        "$current $rest"
                    }

                    else -> {
                        lines.add(current)
                        rest
                    }
                }
        }
        if (current.isNotEmpty()) lines.add(current)
        if (lines.isEmpty()) lines.add("")
        return lines
    }

    /**
     * نص بعلامة في أوله (مثل "1. [2×]  " أو "  + إضافات: ") والسطور التالية بتبدأ بمسافات.
     * [continuationIndent] هو عدد مسافات بداية السطور التالية (الافتراضي = طول [prefix] فتتحاذى تحت النص).
     */
    fun wrapWithPrefix(
        prefix: String,
        text: String,
        totalChars: Int,
        continuationIndent: Int = prefix.length,
    ): List<String> {
        val indent = continuationIndent.coerceAtLeast(0)
        val width = maxOf(8, totalChars - maxOf(prefix.length, indent))
        val chunks = wrap(text, width)
        return chunks.mapIndexed { i, chunk -> (if (i == 0) prefix else " ".repeat(indent)) + chunk }
    }

    /**
     * صف بند فاتورة العميل بثلاث أعمدة: الصنف | الكمية | الإجمالي.
     * كل سطر ناتج طوله بالظبط [totalChars]. الاسم الطويل يكمل في أسطر تحته وعمودا الكمية والإجمالي فاضيين.
     * لو الكمية أو السعر أعرض من عمودهم، العمود بيتوسع (والاسم بيضيق) فالسطر لا يتعدى عرض الورق أبداً.
     */
    fun itemRows(
        name: String,
        qty: String,
        price: String,
        totalChars: Int,
    ): List<String> {
        val gap = if (totalChars > 35) " " else "  "
        val wPrice = maxOf(PRICE_COLUMN, price.length)
        val wQty = maxOf(QTY_COLUMN, qty.length)
        val wName = maxOf(MIN_NAME_WIDTH, totalChars - wPrice - wQty - gap.length * 2)
        val chunks = wrap(name, wName)
        val first = chunks[0].padEnd(wName) + gap + qty.padStart(wQty) + gap + price.padStart(wPrice)
        val blankTail = " ".repeat(gap.length * 2 + wQty + wPrice)
        return listOf(first) + chunks.drop(1).map { it.padEnd(wName) + blankTail }
    }

    /**
     * صف بعمودين: النص على جنب والمبلغ على الجنب التاني (إيصال المرتجع والمشتريات).
     * [suffix] (مثل "× 2") بيتلزق بآخر سطر من الاسم لو يتسع، وإلا ينزل في سطر لوحده فمايتفصلش عن رقمه.
     * أول سطر طوله بالظبط [totalChars]؛ باقي السطور بدون حشو.
     */
    fun labelAmountRows(
        label: String,
        suffix: String,
        amount: String,
        totalChars: Int,
    ): List<String> {
        val width = maxOf(8, totalChars - amount.length - 1)
        val lines = wrap(label, width).toMutableList()
        if (suffix.isNotBlank()) {
            val lastIndex = lines.lastIndex
            val last = lines[lastIndex]
            if (last.isEmpty()) {
                lines[lastIndex] = suffix
            } else if (last.length + 1 + suffix.length <= width) {
                lines[lastIndex] = "$last $suffix"
            } else {
                lines.add(suffix)
            }
        }
        val first = lines[0].padEnd(totalChars - amount.length) + amount
        return listOf(first) + lines.drop(1)
    }
}
