package com.moamen.pos.domain.permission

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverrideGrantsTest {
    private var now = 1_000_000L
    private val grants = OverrideGrants(ttlMs = 60_000L, maxPending = 3, clock = { now })
    private val discount = setOf(ActionPermission.DISCOUNT_APPLY)

    @Test
    fun aGrantIsUsedExactlyOnce() {
        grants.issue(discount, requesterId = 7, approverId = 1)
        assertTrue(grants.consume(discount, 7))
        assertFalse(grants.consume(discount, 7))
    }

    @Test
    fun aGrantBelongsToItsRequesterOnly() {
        grants.issue(discount, requesterId = 7, approverId = 1)
        assertFalse(grants.consume(discount, 8))
        assertTrue(grants.consume(discount, 7))
    }

    @Test
    fun aGrantCoversOnlyTheActionsApproved() {
        grants.issue(discount, requesterId = 7, approverId = 1)
        assertFalse(grants.consume(setOf(ActionPermission.TAX_EXEMPT), 7))
        assertFalse(grants.consume(discount + ActionPermission.DISCOUNT_LIMIT_OVERRIDE, 7))
        assertTrue(grants.consume(discount, 7))
    }

    @Test
    fun aGrantForTwoActionsCoversEitherAlone() {
        grants.issue(discount + ActionPermission.DISCOUNT_LIMIT_OVERRIDE, requesterId = 7, approverId = 1)
        assertTrue(grants.consume(setOf(ActionPermission.DISCOUNT_LIMIT_OVERRIDE), 7))
        assertEquals(0, grants.pendingCount())
    }

    @Test
    fun aScopedGrantMatchesOnlyItsScopeWhileAnUnscopedOneMatchesAny() {
        grants.issue(setOf(ActionPermission.INVOICE_CANCEL), requesterId = 7, approverId = 1, scope = 55)
        assertFalse(grants.consume(setOf(ActionPermission.INVOICE_CANCEL), 7, scope = 56))
        assertFalse(grants.consume(setOf(ActionPermission.INVOICE_CANCEL), 7, scope = null))
        assertTrue(grants.consume(setOf(ActionPermission.INVOICE_CANCEL), 7, scope = 55))

        grants.issue(setOf(ActionPermission.INVOICE_CANCEL), requesterId = 7, approverId = 1)
        assertTrue(grants.consume(setOf(ActionPermission.INVOICE_CANCEL), 7, scope = 99))
    }

    @Test
    fun aGrantExpiresAtTheSecondNotBefore() {
        grants.issue(discount, requesterId = 7, approverId = 1)
        now += 59_999L
        assertEquals(1, grants.pendingCount())
        now += 1L
        assertEquals(0, grants.pendingCount())
        assertFalse(grants.consume(discount, 7))
    }

    @Test
    fun emptyRequirementNeedsNoGrantAndConsumesNothing() {
        grants.issue(discount, requesterId = 7, approverId = 1)
        assertTrue(grants.consume(emptySet(), 7))
        assertEquals(1, grants.pendingCount())
    }

    @Test
    fun theRegistryIsCappedAndDropsTheOldestFirst() {
        repeat(4) { grants.issue(setOf(ActionPermission.entries[it]), requesterId = 7, approverId = 1) }
        assertEquals(3, grants.pendingCount())
        assertFalse(grants.consume(setOf(ActionPermission.entries[0]), 7))
        assertTrue(grants.consume(setOf(ActionPermission.entries[3]), 7))
    }

    @Test
    fun clearForDropsOnlyThatUsersGrants() {
        grants.issue(discount, requesterId = 7, approverId = 1)
        grants.issue(discount, requesterId = 8, approverId = 1)
        grants.clearFor(7)
        assertFalse(grants.consume(discount, 7))
        assertTrue(grants.consume(discount, 8))
        grants.issue(discount, requesterId = 9, approverId = 1)
        grants.clear()
        assertEquals(0, grants.pendingCount())
    }
}
