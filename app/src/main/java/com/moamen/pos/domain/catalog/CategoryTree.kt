package com.moamen.pos.domain.catalog

/** عقدة في شجرة التصنيفات: المعرّف والأب (null = جذر) والاسم. */
data class CategoryNode(
    val id: Long,
    val parentId: Long?,
    val name: String,
)

/** تصنيف مرتّب للعرض مع عمقه (0 = جذر) ومساره الكامل. */
data class CategoryRow(
    val node: CategoryNode,
    val depth: Int,
    val path: String,
)

/** نتيجة التحقق من نقل تصنيف تحت أب جديد. */
enum class ParentCheck { OK, SELF, CYCLE, TOO_DEEP, MISSING_PARENT }

/**
 * منطق خالص لشجرة التصنيفات المتداخلة (بند اختياري في المرحلة 5).
 *
 * قواعد السلامة: لا حلقات، أقصى عمق [MAX_DEPTH] مستويات، والعقدة التي يشير أبوها إلى غير موجود
 * (يتيمة، كما بعد مزامنة ناقصة) تُعامل كجذر بدل أن تختفي، والحلقة الموجودة أصلاً (بيانات تالفة)
 * تُكسر بحيث تظهر كل عقدة مرة واحدة.
 */
object CategoryTree {
    /** أقصى عدد مستويات (جذر + فرعان). */
    const val MAX_DEPTH = 3

    const val PATH_SEPARATOR = " › "

    /** الأب الفعّال: null إن لم يكن له أب أو كان أبوه غير موجود أو أشار لنفسه. */
    private fun effectiveParent(
        node: CategoryNode,
        byId: Map<Long, CategoryNode>,
    ): Long? = node.parentId?.takeIf { it != node.id && it in byId }

    /** الترتيب المسطّح للعرض: كل أب يليه أبناؤه بالاسم، مع العمق والمسار. */
    fun ordered(nodes: List<CategoryNode>): List<CategoryRow> {
        val byId = nodes.associateBy { it.id }
        val children = HashMap<Long?, MutableList<CategoryNode>>()
        for (n in nodes) children.getOrPut(effectiveParent(n, byId)) { mutableListOf() }.add(n)
        val sorter = compareBy<CategoryNode>({ it.name.lowercase() }, { it.id })
        val out = ArrayList<CategoryRow>(nodes.size)
        val seen = HashSet<Long>()

        fun walk(
            parent: Long?,
            depth: Int,
            prefix: String,
        ) {
            for (n in children[parent].orEmpty().sortedWith(sorter)) {
                if (!seen.add(n.id)) continue
                val path = if (prefix.isEmpty()) n.name else prefix + PATH_SEPARATOR + n.name
                out.add(CategoryRow(n, depth, path))
                walk(n.id, depth + 1, path)
            }
        }
        walk(null, 0, "")
        // حلقة تالفة لا جذر لها: تُعرض العقد غير المزارة كجذور كي لا تضيع
        for (n in nodes.sortedWith(sorter)) {
            if (n.id in seen) continue
            seen.add(n.id)
            out.add(CategoryRow(n, 0, n.name))
            walk(n.id, 1, n.name)
        }
        return out
    }

    /** معرّف التصنيف وكل أحفاده (للتصفية: منتجات التصنيف الأب تشمل منتجات فروعه). */
    fun withDescendants(
        nodes: List<CategoryNode>,
        rootId: Long,
    ): Set<Long> {
        val byId = nodes.associateBy { it.id }
        if (rootId !in byId) return setOf(rootId)
        val children = HashMap<Long, MutableList<Long>>()
        for (n in nodes) effectiveParent(n, byId)?.let { children.getOrPut(it) { mutableListOf() }.add(n.id) }
        val result = LinkedHashSet<Long>()
        val queue = ArrayDeque<Long>()
        queue.add(rootId)
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (!result.add(id)) continue
            queue.addAll(children[id].orEmpty())
        }
        return result
    }

    /** عمق العقدة (1 = جذر). يتوقف عند حلقة. */
    fun levelOf(
        nodes: List<CategoryNode>,
        id: Long,
    ): Int {
        val byId = nodes.associateBy { it.id }
        var level = 0
        var cur: Long? = id
        val seen = HashSet<Long>()
        while (cur != null && seen.add(cur)) {
            if (cur !in byId) break
            level++
            cur = byId[cur]?.let { effectiveParent(it, byId) }
        }
        return level
    }

    /** ارتفاع الشجرة تحت العقدة (1 = بلا أبناء). */
    private fun heightBelow(
        nodes: List<CategoryNode>,
        id: Long,
    ): Int {
        val ids = withDescendants(nodes, id)
        return ids.maxOf { levelOf(nodes, it) } - levelOf(nodes, id) + 1
    }

    /** هل يجوز جعل [newParentId] أباً للتصنيف [id]؟ (null = نقله إلى الجذر، مسموح دائماً). */
    fun checkParent(
        nodes: List<CategoryNode>,
        id: Long,
        newParentId: Long?,
    ): ParentCheck {
        val result =
            if (newParentId == null) {
                ParentCheck.OK
            } else if (newParentId == id) {
                ParentCheck.SELF
            } else if (nodes.none { it.id == newParentId }) {
                ParentCheck.MISSING_PARENT
            } else if (newParentId in withDescendants(nodes, id)) {
                ParentCheck.CYCLE
            } else {
                val newLevel = levelOf(nodes, newParentId) + 1
                val subtree = if (nodes.any { it.id == id }) heightBelow(nodes, id) else 1
                if (newLevel + subtree - 1 > MAX_DEPTH) ParentCheck.TOO_DEEP else ParentCheck.OK
            }
        return result
    }

    /** الآباء الممكن اختيارهم لتصنيف (يستثني نفسه وأحفاده وما يتجاوز العمق). */
    fun candidateParents(
        nodes: List<CategoryNode>,
        id: Long?,
    ): List<CategoryRow> =
        ordered(nodes).filter { row ->
            if (id == null) row.depth + 1 < MAX_DEPTH else checkParent(nodes, id, row.node.id) == ParentCheck.OK
        }

    /** مسار التصنيف الكامل للعرض؛ الاسم وحده إن لم يوجد. */
    fun pathName(
        nodes: List<CategoryNode>,
        id: Long,
    ): String? = ordered(nodes).firstOrNull { it.node.id == id }?.path
}
