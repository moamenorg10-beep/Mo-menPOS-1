package com.moamen.pos.domain.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryTreeTest {
    private fun n(
        id: Long,
        parent: Long?,
        name: String,
    ) = CategoryNode(id, parent, name)

    private val tree =
        listOf(
            n(1, null, "drinks"),
            n(2, 1, "hot"),
            n(3, 1, "cold"),
            n(4, 2, "tea"),
            n(5, null, "food"),
        )

    @Test
    fun orderedPlacesChildrenUnderParentsWithDepthAndPath() {
        val rows = CategoryTree.ordered(tree)
        assertEquals(listOf(1L, 3L, 2L, 4L, 5L), rows.map { it.node.id })
        assertEquals(listOf(0, 1, 1, 2, 0), rows.map { it.depth })
        assertEquals("drinks › hot › tea", rows.first { it.node.id == 4L }.path)
    }

    @Test
    fun orphanIsTreatedAsRoot() {
        val rows = CategoryTree.ordered(listOf(n(1, 99, "a"), n(2, 1, "b")))
        assertEquals(listOf(1L, 2L), rows.map { it.node.id })
        assertEquals(listOf(0, 1), rows.map { it.depth })
    }

    @Test
    fun corruptCycleStillShowsEveryNodeOnce() {
        val rows = CategoryTree.ordered(listOf(n(1, 2, "a"), n(2, 1, "b"), n(3, null, "c")))
        assertEquals(setOf(1L, 2L, 3L), rows.map { it.node.id }.toSet())
        assertEquals(3, rows.size)
    }

    @Test
    fun selfParentIsTreatedAsRoot() {
        val rows = CategoryTree.ordered(listOf(n(1, 1, "a")))
        assertEquals(1, rows.size)
        assertEquals(0, rows[0].depth)
    }

    @Test
    fun descendantsIncludeRootAndAllLevels() {
        assertEquals(setOf(1L, 2L, 3L, 4L), CategoryTree.withDescendants(tree, 1))
        assertEquals(setOf(5L), CategoryTree.withDescendants(tree, 5))
        assertEquals(setOf(77L), CategoryTree.withDescendants(tree, 77))
    }

    @Test
    fun descendantsTerminateOnCorruptCycle() {
        val ids = CategoryTree.withDescendants(listOf(n(1, 2, "a"), n(2, 1, "b")), 1)
        assertEquals(setOf(1L, 2L), ids)
    }

    @Test
    fun levelOfCountsFromOne() {
        assertEquals(1, CategoryTree.levelOf(tree, 1))
        assertEquals(3, CategoryTree.levelOf(tree, 4))
        assertEquals(0, CategoryTree.levelOf(tree, 42))
    }

    @Test
    fun rootMoveIsAlwaysAllowed() {
        assertEquals(ParentCheck.OK, CategoryTree.checkParent(tree, 4, null))
    }

    @Test
    fun selfAndDescendantParentsAreRejected() {
        assertEquals(ParentCheck.SELF, CategoryTree.checkParent(tree, 1, 1))
        assertEquals(ParentCheck.CYCLE, CategoryTree.checkParent(tree, 1, 4))
        assertEquals(ParentCheck.CYCLE, CategoryTree.checkParent(tree, 2, 4))
    }

    @Test
    fun missingParentIsRejected() {
        assertEquals(ParentCheck.MISSING_PARENT, CategoryTree.checkParent(tree, 5, 99))
    }

    @Test
    fun depthLimitCountsTheMovedSubtree() {
        // 5 (جذر) تحت 4 (مستوى 3) => مستوى 4: مرفوض
        assertEquals(ParentCheck.TOO_DEEP, CategoryTree.checkParent(tree, 5, 4))
        // 1 (له فرعان بعمق 3) تحت 5 => مستوى 4 للحفيد: مرفوض
        assertEquals(ParentCheck.TOO_DEEP, CategoryTree.checkParent(tree, 1, 5))
        // 3 (ورقة) تحت 2 => مستوى 3: مسموح
        assertEquals(ParentCheck.OK, CategoryTree.checkParent(tree, 3, 2))
    }

    @Test
    fun candidateParentsExcludeSelfDescendantsAndTooDeep() {
        val forTwo = CategoryTree.candidateParents(tree, 2).map { it.node.id }
        assertTrue(2L !in forTwo && 4L !in forTwo)
        assertTrue(1L in forTwo && 5L in forTwo)
        val forNew = CategoryTree.candidateParents(tree, null).map { it.node.id }
        assertTrue(4L !in forNew)
        assertTrue(2L in forNew)
    }

    @Test
    fun pathNameOfMissingIsNull() {
        assertEquals(null, CategoryTree.pathName(tree, 99))
        assertEquals("drinks › cold", CategoryTree.pathName(tree, 3))
    }
}
