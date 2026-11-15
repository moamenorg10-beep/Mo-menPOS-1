package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.moamen.pos.data.model.User
import kotlinx.coroutines.flow.Flow

/** المستخدمون والصلاحيات. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface UserDao {
    // --- Users & Permissions ---
    @Query("SELECT * FROM users ORDER BY id ASC")
    fun getAllUsers(): Flow<List<User>>

    @Query("SELECT * FROM users WHERE isActive = 1 ORDER BY id ASC")
    fun getActiveUsers(): Flow<List<User>>

    @Query("SELECT * FROM users ORDER BY id ASC")
    suspend fun getAllUsersSync(): List<User>

    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun getUserByUsername(username: String): User?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: Long): User?

    // ABORT (لا REPLACE): مع القيد الفريد على username، REPLACE كان سيحذف الحساب الآخر بصمت
    // (وتتصفّر orders.userId له عبر SET_NULL). التكرار يجب أن يفشل بوضوح.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: User): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUsers(users: List<User>): List<Long>

    @Update
    suspend fun updateUser(user: User)

    @Query("DELETE FROM users WHERE id = :id")
    suspend fun deleteUser(id: Long)

    @Query("DELETE FROM users")
    suspend fun deleteAllUsers()

    @Query("SELECT COUNT(*) FROM users")
    suspend fun getUsersCount(): Int
}
