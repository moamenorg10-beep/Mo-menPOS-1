package com.moamen.pos.di

import android.content.Context
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.DatabaseMaintenance
import com.moamen.pos.data.repository.CustomerContactsRepository
import com.moamen.pos.data.repository.ExportRepository
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.data.repository.ReportRepository
import com.moamen.pos.data.repository.StockCountRepository
import com.moamen.pos.data.repository.TaxRepository

@Suppress("LongParameterList") // حاوية تبعيات: كل مستودع جديد حقل جديد
class AppContainer private constructor(
    val database: AppDatabase,
    val posRepository: PosRepository,
    val reportRepository: ReportRepository,
    val customerContactsRepository: CustomerContactsRepository,
    val lookupRepository: LookupRepository,
    val taxRepository: TaxRepository,
    val stockCountRepository: StockCountRepository,
    val exportRepository: ExportRepository,
    val databaseMaintenance: DatabaseMaintenance,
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
                lookupRepository = LookupRepository(dao),
                taxRepository = TaxRepository(dao),
                stockCountRepository = StockCountRepository(dao),
                exportRepository = ExportRepository(dao),
                databaseMaintenance = DatabaseMaintenance(database),
            )
        }
    }
}
