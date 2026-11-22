package com.moamen.pos.data.model

/** شكل الطاولة على الخريطة (قيم نصية علشان تتخزن في JSON من غير تحويل). */
object TableShape {
    const val ROUND = "ROUND"
    const val SQUARE = "SQUARE"
    const val RECT = "RECT"

    val ALL = listOf(ROUND, SQUARE, RECT)

    fun normalize(raw: String?): String = if (raw in ALL) raw.orEmpty() else SQUARE
}

/** حالة الطاولة: فاضية (أخضر)، محجوزة (أصفر)، مشغولة (أحمر). المشغولة بتتحسب من الطلبات المفتوحة. */
enum class TableStatus { FREE, RESERVED, OCCUPIED }

/** سبب رفض طاولة وقت الإضافة أو التعديل (الواجهة بتحوّله لرسالة من `strings.xml`). */
enum class TableMapProblem { EMPTY, TOO_LONG, INVALID_CHARS, DUPLICATE, LIMIT_REACHED, BAD_SEATS }

/**
 * طاولة على الخريطة. [number] دايماً بالصيغة الموحّدة ([TableNumbers.canonical]) علشان تتطابق مع
 * `tableNumber` على الطلب المفتوح. [reserved] حجز يدوي بيتخزن على الجهاز بس.
 */
data class TableDef(
    val number: String,
    val shape: String = TableShape.SQUARE,
    val seats: Int = TableMapRules.DEFAULT_SEATS,
    val reserved: Boolean = false,
)

/**
 * طاولة جاهزة للعرض بعد حساب حالتها. [openOrder] هو الطلب المفتوح (فاتورة معلقة) على الطاولة لو موجود،
 * و[orderTotal] إجماليه بالقروش. [onMap] = false معناها الطاولة مش مضافة للخريطة بس عليها طلب مفتوح،
 * فبتظهر برضه علشان الطلب ما يختفيش.
 */
data class TableSlot(
    val def: TableDef,
    val status: TableStatus,
    val openOrder: HeldInvoiceWithDetails?,
    val onMap: Boolean,
) {
    val number: String get() = def.number
    val orderTotal: Long? get() = openOrder?.totalAmount
}

/** مقاس رسم الطاولة بالـ dp (من غير تعريف Compose هنا علشان تتختبر بدون واجهة). */
data class TableSizeDp(
    val width: Int,
    val height: Int,
)

/**
 * قواعد خريطة الطاولات (نقية، من غير أندرويد): التنقية والتحقق والترتيب وحساب الحالة والمقاسات.
 * الخريطة تخزين على الجهاز بس ([com.moamen.pos.util.TableMapStore])، ومفيش جدول في قاعدة البيانات:
 * الطلب المفتوح فضل هو المصدر الوحيد للحقيقة (قرار الطاولات في الخطة).
 */
object TableMapRules {
    const val MAX_TABLES = 60
    const val MIN_SEATS = 1
    const val MAX_SEATS = 20
    const val DEFAULT_SEATS = 4
    const val QUICK_GENERATE_COUNT = 10

    private val byNumber = compareBy<TableDef>({ it.number.toIntOrNull() ?: Int.MAX_VALUE }, { it.number })

    /** تنقية قائمة (من التخزين أو من تعديل): أرقام موحّدة وسليمة، من غير تكرار، بمقاعد وشكل صالحين، ومرتبة. */
    fun sanitize(raw: List<TableDef>): List<TableDef> {
        val seen = mutableSetOf<String>()
        val clean = mutableListOf<TableDef>()
        for (t in raw) {
            val number = TableNumbers.canonical(t.number)
            if (TableNumbers.problemOf(number) != null || !seen.add(number)) continue
            clean +=
                TableDef(
                    number = number,
                    shape = TableShape.normalize(t.shape),
                    seats = t.seats.coerceIn(MIN_SEATS, MAX_SEATS),
                    reserved = t.reserved,
                )
            if (clean.size >= MAX_TABLES) break
        }
        return clean.sortedWith(byNumber)
    }

    /**
     * null لو [candidate] سليمة. [replacing] هو رقم الطاولة اللي بتتعدّل (بتتستثنى من فحص التكرار)،
     * أو null لو إضافة جديدة (وساعتها بيتفحص الحد الأقصى).
     */
    fun validate(
        candidate: TableDef,
        existing: List<TableDef>,
        replacing: String?,
    ): TableMapProblem? {
        when (TableNumbers.problemOf(candidate.number)) {
            TableNumberProblem.EMPTY -> return TableMapProblem.EMPTY
            TableNumberProblem.TOO_LONG -> return TableMapProblem.TOO_LONG
            TableNumberProblem.INVALID_CHARS -> return TableMapProblem.INVALID_CHARS
            null -> Unit
        }
        if (candidate.seats !in MIN_SEATS..MAX_SEATS) return TableMapProblem.BAD_SEATS
        val wanted = TableNumbers.canonical(candidate.number)
        val others = existing.filter { it.number != replacing }
        if (others.any { it.number == wanted }) return TableMapProblem.DUPLICATE
        if (replacing == null && existing.size >= MAX_TABLES) return TableMapProblem.LIMIT_REACHED
        return null
    }

    /** بيستبدل [replacing] بـ [candidate] (أو بيضيفها لو null) وبيرجّع القائمة منقّاة. افحص [validate] قبلها. */
    fun upsert(
        existing: List<TableDef>,
        candidate: TableDef,
        replacing: String?,
    ): List<TableDef> = sanitize(existing.filter { it.number != replacing } + candidate)

    fun remove(
        existing: List<TableDef>,
        number: String,
    ): List<TableDef> = existing.filter { it.number != number }

    /** أصغر رقم موجب مش مستخدم، كاقتراح لطاولة جديدة. */
    fun nextNumber(existing: List<TableDef>): String {
        val used = existing.map { it.number }.toSet()
        var n = 1
        while (n.toString() in used) n++
        return n.toString()
    }

    /** [count] طاولة مربعة بأرقام 1..count (بتكمّل على الموجود من غير تكرار)، للبداية السريعة. */
    fun generate(
        existing: List<TableDef>,
        count: Int = QUICK_GENERATE_COUNT,
    ): List<TableDef> {
        var result = existing
        repeat(count) {
            if (result.size < MAX_TABLES) {
                result = sanitize(result + TableDef(number = nextNumber(result)))
            }
        }
        return result
    }

    /**
     * طاولات الخريطة بحالتها، مرتبة. المشغولة = عليها طلب مفتوح (أولوية على الحجز). وأي طلب مفتوح على رقم
     * مش في الخريطة بيتضاف كطاولة مربعة مشغولة ([TableSlot.onMap] = false) علشان ما يتخفّاش.
     */
    fun buildSlots(
        defs: List<TableDef>,
        openOrders: List<HeldInvoiceWithDetails>,
    ): List<TableSlot> {
        val byTable = LinkedHashMap<String, HeldInvoiceWithDetails>()
        for (open in openOrders) {
            val number = TableNumbers.canonical(open.heldInvoice.tableNumber)
            if (number.isNotEmpty()) byTable.putIfAbsent(number, open)
        }
        val onMap =
            defs.map { def ->
                val open = byTable[def.number]
                TableSlot(
                    def = def,
                    status =
                        when {
                            open != null -> TableStatus.OCCUPIED
                            def.reserved -> TableStatus.RESERVED
                            else -> TableStatus.FREE
                        },
                    openOrder = open,
                    onMap = true,
                )
            }
        val known = defs.map { it.number }.toSet()
        val offMap =
            byTable
                .filterKeys { it !in known }
                .map { (number, open) ->
                    TableSlot(TableDef(number = number), TableStatus.OCCUPIED, open, onMap = false)
                }
        return (onMap + offMap).sortedWith(compareBy({ it.number.toIntOrNull() ?: Int.MAX_VALUE }, { it.number }))
    }

    /** عدد الطاولات في كل حالة، للعدّادات في أعلى الخريطة. */
    fun counts(slots: List<TableSlot>): Map<TableStatus, Int> =
        TableStatus.entries.associateWith { status -> slots.count { it.status == status } }

    /** مقاس رسم الطاولة حسب الشكل وعدد المقاعد (كل ما المقاعد تزيد الطاولة تكبر). */
    fun sizeDp(
        shape: String,
        seats: Int,
    ): TableSizeDp {
        val tier =
            when {
                seats <= 4 -> 0
                seats <= 6 -> 1
                else -> 2
            }
        return when (TableShape.normalize(shape)) {
            TableShape.ROUND -> (92 + 10 * tier).let { TableSizeDp(it, it) }
            TableShape.RECT -> TableSizeDp(width = 116 + 16 * tier, height = 84 + 4 * tier)
            else -> (88 + 10 * tier).let { TableSizeDp(it, it) }
        }
    }
}
