package com.moamen.pos.domain.permission

import com.moamen.pos.data.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionPermissionsTest {
    @Test
    fun keysAreUniqueAndRoundTrip() {
        val keys = ActionPermission.entries.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        ActionPermission.entries.forEach { assertEquals(it, ActionPermission.fromKey(it.key)) }
        assertNull(ActionPermission.fromKey("no.such.key"))
    }

    @Test
    fun everyPermissionBelongsToAGroupAndEveryGroupHasOne() {
        assertEquals(ActionGroup.entries.toSet(), ActionPermission.entries.map { it.group }.toSet())
    }

    @Test
    fun parseKeepsNullAsFollowTemplateAndEmptyAsNone() {
        assertNull(ActionPermissions.parse(null))
        assertEquals(emptySet<ActionPermission>(), ActionPermissions.parse(""))
        assertEquals(emptySet<ActionPermission>(), ActionPermissions.parse(" , ,"))
    }

    @Test
    fun parseIgnoresUnknownKeysSoANewerBackupStillLoads() {
        val parsed = ActionPermissions.parse("discount.apply,future.thing, cost.view ")
        assertEquals(setOf(ActionPermission.DISCOUNT_APPLY, ActionPermission.COST_VIEW), parsed)
    }

    @Test
    fun serializeIsCatalogOrderedAndStable() {
        val a = ActionPermissions.serialize(setOf(ActionPermission.COST_VIEW, ActionPermission.DISCOUNT_APPLY))
        val b = ActionPermissions.serialize(setOf(ActionPermission.DISCOUNT_APPLY, ActionPermission.COST_VIEW))
        assertEquals(a, b)
        assertEquals("discount.apply,cost.view", a)
        assertEquals(ActionPermissions.ALL, ActionPermissions.parse(ActionPermissions.serialize(ActionPermissions.ALL)))
        assertEquals("", ActionPermissions.serialize(emptySet()))
    }

    @Test
    fun adminAlwaysHasEverythingWhateverIsStored() {
        assertEquals(ActionPermissions.ALL, ActionPermissions.effective(UserRole.ADMIN, ""))
        assertEquals(ActionPermissions.ALL, ActionPermissions.effective(UserRole.ADMIN, "cost.view"))
        ActionPermission.entries.forEach {
            assertTrue(ActionPermissions.allows(UserRole.ADMIN, "", it, enforced = true))
            assertTrue(ActionPermissions.allows(UserRole.ADMIN, "", it, enforced = false))
        }
    }

    @Test
    fun nullStoredFollowsTheRoleTemplate() {
        UserRole.ALL.forEach { role ->
            assertEquals(ActionPermissions.template(role), ActionPermissions.effective(role, null))
        }
    }

    @Test
    fun storedSetReplacesTheTemplateNotExtendsIt() {
        val stored = ActionPermissions.serialize(setOf(ActionPermission.COST_VIEW))
        assertEquals(setOf(ActionPermission.COST_VIEW), ActionPermissions.effective(UserRole.CASHIER, stored))
        assertEquals(emptySet<ActionPermission>(), ActionPermissions.effective(UserRole.SUPERVISOR, ""))
    }

    @Test
    fun templatesMirrorWhatEachRoleDidBeforeThisPhase() {
        val supervisor = ActionPermissions.template(UserRole.SUPERVISOR)
        assertFalse(ActionPermission.TAX_EXEMPT in supervisor) // كان للمدير وحده
        assertEquals(ActionPermissions.ALL - ActionPermission.TAX_EXEMPT, supervisor)

        val cashier = ActionPermissions.template(UserRole.CASHIER)
        assertTrue(ActionPermission.DISCOUNT_APPLY in cashier)
        assertTrue(ActionPermission.INVOICE_CANCEL in cashier)
        assertTrue(ActionPermission.SALE_RETURN in cashier)
        listOf(
            ActionPermission.TAX_EXEMPT,
            ActionPermission.SELL_OUT_OF_STOCK,
            ActionPermission.DISCOUNT_LIMIT_OVERRIDE,
            ActionPermission.COST_VIEW,
            ActionPermission.STOCK_ADJUST,
            ActionPermission.CASH_MOVEMENT,
            ActionPermission.REPORTS_EXPORT,
        ).forEach { assertFalse(it.key, it in cashier) }

        val stock = ActionPermissions.template(UserRole.INVENTORY_MANAGER)
        assertEquals(setOf(ActionPermission.STOCK_ADJUST, ActionPermission.COST_VIEW), stock)
    }

    @Test
    fun unknownRoleFallsBackToTheCashierTemplate() {
        assertEquals(ActionPermissions.template(UserRole.CASHIER), ActionPermissions.template("SOMETHING_ELSE"))
    }

    @Test
    fun legacyModeAllowsEverythingExceptTaxExemptForNonAdmins() {
        ActionPermission.entries.forEach { action ->
            val expected = action != ActionPermission.TAX_EXEMPT
            UserRole.ALL.filter { it != UserRole.ADMIN }.forEach { role ->
                assertEquals("$role $action", expected, ActionPermissions.allows(role, "", action, enforced = false))
            }
        }
    }

    @Test
    fun enforcedModeUsesTheStoredOrTemplateSet() {
        assertFalse(ActionPermissions.allows(UserRole.CASHIER, null, ActionPermission.SELL_OUT_OF_STOCK, enforced = true))
        assertTrue(ActionPermissions.allows(UserRole.SUPERVISOR, null, ActionPermission.SELL_OUT_OF_STOCK, enforced = true))
        val custom = ActionPermissions.serialize(setOf(ActionPermission.SELL_OUT_OF_STOCK))
        assertTrue(ActionPermissions.allows(UserRole.CASHIER, custom, ActionPermission.SELL_OUT_OF_STOCK, enforced = true))
        assertFalse(ActionPermissions.allows(UserRole.CASHIER, custom, ActionPermission.DISCOUNT_APPLY, enforced = true))
    }

    @Test
    fun missingListsOnlyWhatIsNotHeld() {
        val stored = ActionPermissions.serialize(setOf(ActionPermission.DISCOUNT_APPLY))
        val needed = setOf(ActionPermission.DISCOUNT_APPLY, ActionPermission.DISCOUNT_LIMIT_OVERRIDE)
        assertEquals(
            setOf(ActionPermission.DISCOUNT_LIMIT_OVERRIDE),
            ActionPermissions.missing(UserRole.CASHIER, stored, needed, enforced = true),
        )
        assertEquals(emptySet<ActionPermission>(), ActionPermissions.missing(UserRole.CASHIER, stored, needed, enforced = false))
        assertEquals(emptySet<ActionPermission>(), ActionPermissions.missing(UserRole.ADMIN, "", needed, enforced = true))
    }

    @Test
    fun nobodyCanGrantWhatTheyDoNotHold() {
        val actor = setOf(ActionPermission.DISCOUNT_APPLY, ActionPermission.COST_VIEW)
        val existing = setOf(ActionPermission.DISCOUNT_APPLY)
        assertTrue(ActionPermissions.isGrantAllowed(actor, existing, setOf(ActionPermission.DISCOUNT_APPLY, ActionPermission.COST_VIEW)))
        assertFalse(ActionPermissions.isGrantAllowed(actor, existing, existing + ActionPermission.TAX_EXEMPT))
        // السحب مسموح، وإبقاء ما لا يملكه المنفِّذ على مستخدم يملكه أصلاً مسموح (لا منح جديد)
        assertTrue(ActionPermissions.isGrantAllowed(actor, existing + ActionPermission.TAX_EXEMPT, existing + ActionPermission.TAX_EXEMPT))
        assertTrue(ActionPermissions.isGrantAllowed(emptySet(), existing, emptySet()))
        assertTrue(ActionPermissions.isGrantAllowed(ActionPermissions.ALL, emptySet(), ActionPermissions.ALL))
    }
}
