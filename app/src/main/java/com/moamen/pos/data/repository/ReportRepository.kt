package com.moamen.pos.data.repository

import com.moamen.pos.data.dao.ReconciliationDao
import com.moamen.pos.data.dao.ReportDao

/** Application boundary for read-only report queries and balance reconciliation. */
class ReportRepository(
    reports: ReportDao,
    reconciliation: ReconciliationDao,
) : ReportDao by reports,
    ReconciliationDao by reconciliation
