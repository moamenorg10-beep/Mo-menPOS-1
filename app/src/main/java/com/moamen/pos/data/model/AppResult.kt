package com.moamen.pos.data.model

import android.database.sqlite.SQLiteException
import java.io.IOException
import java.util.concurrent.CancellationException

sealed interface AppError {
    data object Database : AppError

    data object Storage : AppError

    data object PermissionDenied : AppError

    data object InvalidInput : AppError

    data object Conflict : AppError
}

sealed interface AppResult<out T> {
    data class Success<T>(
        val value: T,
    ) : AppResult<T>

    data class Failure(
        val error: AppError,
    ) : AppResult<Nothing>
}

suspend inline fun <T> appResultOf(crossinline operation: suspend () -> T): AppResult<T> =
    try {
        AppResult.Success(operation())
    } catch (e: CancellationException) {
        throw e
    } catch (_: SQLiteException) {
        AppResult.Failure(AppError.Database)
    } catch (_: IOException) {
        AppResult.Failure(AppError.Storage)
    } catch (_: SecurityException) {
        AppResult.Failure(AppError.PermissionDenied)
    } catch (_: IllegalArgumentException) {
        AppResult.Failure(AppError.InvalidInput)
    } catch (_: IllegalStateException) {
        AppResult.Failure(AppError.Conflict)
    }
