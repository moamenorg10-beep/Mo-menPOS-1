package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FreshDatabaseTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun freshDatabaseHasZeroCategoriesAndZeroUsers() =
        runBlocking {
            val categories = db.posDao().getAllCategoriesSync()
            val users = db.posDao().getAllUsersSync()

            assertEquals("عدد صفوف categories يجب أن يكون 0 في قاعدة جديدة", 0, categories.size)
            assertEquals("عدد صفوف users يجب أن يكون 0 في قاعدة جديدة", 0, users.size)
        }
}
