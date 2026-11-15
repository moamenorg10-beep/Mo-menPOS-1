package com.moamen.pos

import android.database.sqlite.SQLiteException
import com.moamen.pos.data.model.AppError
import com.moamen.pos.data.model.AppResult
import com.moamen.pos.data.model.appResultOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CancellationException

class AppResultTest {
    @Test
    fun mapsExpectedFailuresWithoutExposingExceptionDetails() =
        runTest {
            assertEquals(
                AppError.Database,
                (appResultOf { throw SQLiteException("sql detail") } as AppResult.Failure).error,
            )
            assertEquals(
                AppError.Storage,
                (appResultOf { throw IOException("path detail") } as AppResult.Failure).error,
            )
            assertEquals(
                AppError.PermissionDenied,
                (appResultOf { throw SecurityException("permission detail") } as AppResult.Failure).error,
            )
            assertEquals(
                AppError.InvalidInput,
                (appResultOf { throw IllegalArgumentException("input detail") } as AppResult.Failure).error,
            )
            assertEquals(
                AppError.Conflict,
                (appResultOf { throw IllegalStateException("state detail") } as AppResult.Failure).error,
            )
        }

    @Test
    fun rethrowsCancellation() =
        runTest {
            assertThrows(CancellationException::class.java) {
                kotlinx.coroutines.runBlocking {
                    appResultOf { throw CancellationException("cancelled") }
                }
            }
        }
}
