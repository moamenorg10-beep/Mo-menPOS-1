package com.moamen.pos.data.repository

import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.domain.imports.ImportOutcome
import com.moamen.pos.domain.imports.ImportPlan
import com.moamen.pos.domain.imports.ImportRequest

/** معالج الاستيراد (خطة Aronium 5ج): المعاينة بلا كتابة، والتنفيذ في معاملة واحدة. */
class ImportRepository(
    private val dao: PosDao,
) {
    suspend fun preview(request: ImportRequest): ImportPlan = dao.planImport(request)

    suspend fun execute(request: ImportRequest): ImportOutcome = dao.executeImport(request)
}
