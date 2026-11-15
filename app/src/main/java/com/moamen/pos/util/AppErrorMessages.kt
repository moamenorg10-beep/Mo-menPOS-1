package com.moamen.pos.util

import android.content.Context
import com.moamen.pos.R
import com.moamen.pos.data.model.AppError

fun Context.appErrorMessage(error: AppError): String =
    getString(
        when (error) {
            AppError.Database -> R.string.operation_error_database
            AppError.Storage -> R.string.operation_error_storage
            AppError.PermissionDenied -> R.string.operation_error_permission
            AppError.InvalidInput -> R.string.operation_error_input
            AppError.Conflict -> R.string.operation_error_conflict
        },
    )
