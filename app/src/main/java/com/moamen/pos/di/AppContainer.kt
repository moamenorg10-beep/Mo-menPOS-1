package com.moamen.pos.di

import android.content.Context
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.repository.CustomerContactsRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.data.repository.ReportRepository

class AppContainer private constructor(
    val database: AppDatabase,
    val posRepository: PosRepository,
    val reportRepository: ReportRepository,
    val customerContactsRepository: CustomerContactsRepository,
) {
    companion object {
        fun create(context: Context): AppContainer {
            val database = AppDatabase.getDatabase(context)
            val dao = database.posDao()
            return AppContainer(
                database = database,
                posRepository = PosRepository(dao),
                reportRepository = ReportRepository(dao, dao),
                customerContactsRepository = CustomerContactsRepository(database.customerContactsDao()),
            )
        }
    }
}
