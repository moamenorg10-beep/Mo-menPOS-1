package com.moamen.pos

import com.moamen.pos.data.model.User
import com.moamen.pos.util.BackupHelper
import com.moamen.pos.util.PasswordHasher
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * خطة 4.3: خاصية `User.passwordHash` (كانت `password`) مع بقاء العمود ومفتاح JSON في النسخ الاحتياطي `password`.
 *
 * إعادة التسمية على مستوى Kotlin فقط. لو تغيّر اسم العمود لوجب Migration، ولو تغيّر مفتاح JSON لما قرأت
 * النسخة الجديدة ملفات قديمة (والتطبيق يقبل ملفات النسخ الاحتياطي القديمة).
 */
class Phase4PasswordColumnTest : StockTestBase() {
    private fun usersColumns(): List<String> =
        db.openHelper.readableDatabase.query("PRAGMA table_info(users)").use { c ->
            val nameIdx = c.getColumnIndexOrThrow("name")
            buildList { while (c.moveToNext()) add(c.getString(nameIdx)) }
        }

    @Test
    fun usersTable_keepsPasswordColumnName() {
        val columns = usersColumns()
        assertTrue("العمود password يجب أن يبقى: $columns", "password" in columns)
        assertFalse("لا عمود passwordHash: $columns", "passwordHash" in columns)
    }

    @Test
    fun passwordHash_roundTripsThroughTheDatabase() {
        val hash = PasswordHasher.hash("Password123")
        val id = runBlocking { dao.insertUser(User(username = "u", displayName = "م", passwordHash = hash)) }
        val stored =
            db.openHelper.readableDatabase.query("SELECT password FROM users WHERE id = $id").use { c ->
                c.moveToFirst()
                c.getString(0)
            }
        assertEquals(hash, stored)
        assertEquals(hash, runBlocking { dao.getUserById(id) }?.passwordHash)
    }

    @Test
    fun backupJson_keepsPasswordKey() {
        val hash = PasswordHasher.hash("Password123")
        val json =
            BackupHelper.createFullBackupJson(
                BackupHelper.FullBackupData(users = listOf(User(id = 1, username = "u", displayName = "م", passwordHash = hash))),
            )
        val userJson = JSONObject(json).getJSONArray("users").getJSONObject(0)
        assertEquals(hash, userJson.getString("password"))
        assertFalse("المفتاح الجديد يجب ألا يظهر في النسخة", userJson.has("passwordHash"))
        assertEquals(
            hash,
            BackupHelper
                .parseFullBackupJson(json)
                .users
                .single()
                .passwordHash,
        )
    }

    @Test
    fun exportedSchema_mapsPasswordHashToPasswordColumn() {
        val schemaFile =
            File("schemas/com.moamen.pos.data.AppDatabase/1.json").takeIf { it.exists() }
                ?: File("app/schemas/com.moamen.pos.data.AppDatabase/1.json")
        assertTrue("ملف المخطط غير موجود", schemaFile.exists())
        val entities = JSONObject(schemaFile.readText()).getJSONObject("database").getJSONArray("entities")
        val users = (0 until entities.length()).map { entities.getJSONObject(it) }.first { it.getString("tableName") == "users" }
        val fields = users.getJSONArray("fields")
        val field = (0 until fields.length()).map { fields.getJSONObject(it) }.first { it.getString("columnName") == "password" }
        assertEquals("passwordHash", field.getString("fieldPath"))
    }
}
