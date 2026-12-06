package com.moamen.pos

import com.moamen.pos.data.model.User
import com.moamen.pos.util.BackupHelper
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** المرحلة 2: صلاحيات العمليات تسافر مع النسخة الاحتياطية، والنسخ القديمة بلا الحقل تعود «اتبع قالب الدور». */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ActionPermissionsBackupTest {
    private fun cashier(
        id: Long,
        permissions: String?,
    ) = User(id = id, username = "u$id", displayName = "U$id", passwordHash = "x", role = "CASHIER", actionPermissions = permissions)

    private fun backupOf(vararg users: User) = BackupHelper.FullBackupData(version = BackupHelper.FORMAT_VERSION, users = users.toList())

    @Test
    fun explicitAndEmptyAndNullPermissionsRoundTrip() {
        val users =
            listOf(
                cashier(1, "discount.apply,cost.view"),
                cashier(2, ""),
                cashier(3, null),
            )
        val restored = BackupHelper.parseFullBackupJson(BackupHelper.createFullBackupJson(backupOf(*users.toTypedArray())))
        assertEquals(listOf("discount.apply,cost.view", "", null), restored.users.sortedBy { it.id }.map { it.actionPermissions })
    }

    @Test
    fun aBackupWithoutTheFieldMeansFollowTheRoleTemplate() {
        val user = cashier(1, "cost.view")
        val json = JSONObject(BackupHelper.createFullBackupJson(backupOf(user)))
        json.getJSONArray("users").getJSONObject(0).remove("actionPermissions")
        val restored = BackupHelper.parseFullBackupJson(json.toString())
        assertNull(restored.users.single().actionPermissions)
    }
}
