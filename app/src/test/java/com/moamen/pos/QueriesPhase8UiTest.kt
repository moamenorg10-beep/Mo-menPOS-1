package com.moamen.pos

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.moamen.pos.ui.screens.reports.ReportCatalog
import com.moamen.pos.ui.screens.reports.ReportColumn
import com.moamen.pos.ui.screens.reports.ReportExportDialog
import com.moamen.pos.ui.screens.reports.ReportExportJob
import com.moamen.pos.ui.screens.reports.ReportExportMeta
import com.moamen.pos.ui.screens.reports.ReportRequest
import com.moamen.pos.ui.screens.reports.ReportTable
import com.moamen.pos.ui.screens.reports.ReportTableRow
import com.moamen.pos.ui.screens.reports.ReportTables
import com.moamen.pos.ui.screens.reports.ReportViewerScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** خطة صفحة الاستعلامات — المرحلة 8: زر التصدير في العارض ونافذة التصدير ومساراتها الأربعة. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QueriesPhase8UiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val def = ReportCatalog.all.first { it.legacyView == null }
    private val request = ReportRequest(def = def, fromMillis = 0L, toMillis = Long.MAX_VALUE)
    private val meta = ReportExportMeta("متجر", "الفرع", "", "الفترة: اليوم", "2026/11/08 10:00")
    private val table =
        ReportTable(
            title = "تقرير تجريبي",
            columns = listOf(ReportColumn("البند"), ReportColumn("القيمة")),
            rows = listOf(ReportTableRow(listOf("أ", "1.00"))),
        )

    @Test
    fun viewer_showsExportButton_andInvokesCallback() {
        var exports = 0
        composeRule.setContent {
            ReportViewerScreen(
                request = request,
                table = table,
                storeName = "متجر",
                branchName = "الفرع",
                periodText = "الفترة: اليوم",
                onBack = {},
                onExport = { exports++ },
            )
        }
        composeRule.onNodeWithTag("report_export_button").assertIsDisplayed().performClick()
        assertEquals(1, exports)
    }

    @Test
    fun viewer_hidesExportButton_forPlaceholderTables() {
        composeRule.setContent {
            ReportViewerScreen(
                request = request,
                table = ReportTables.loading(def),
                storeName = "متجر",
                branchName = "الفرع",
                periodText = "الفترة: اليوم",
                onBack = {},
                onExport = {},
            )
        }
        composeRule.onAllNodesWithTagCount("report_export_button", 0)
    }

    @Test
    fun exportDialog_wiresAllFourActions() {
        val clicks = mutableListOf<String>()
        composeRule.setContent {
            ReportExportDialog(
                job = ReportExportJob(table, meta),
                onDismiss = { clicks.add("close") },
                onPrint = { clicks.add("print") },
                onSavePdf = { clicks.add("pdf") },
                onSaveCsv = { clicks.add("csv") },
                onShareText = { clicks.add("text") },
            )
        }
        composeRule.onNodeWithTag("report_export_dialog").assertIsDisplayed()
        listOf("print", "pdf", "csv", "text").forEach { name ->
            composeRule.onNodeWithTag("report_export_$name").assertIsDisplayed().performClick()
        }
        composeRule.onNodeWithTag("report_export_close").performClick()
        assertEquals(listOf("print", "pdf", "csv", "text", "close"), clicks)
    }
}

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTagCount(
    tag: String,
    expected: Int,
) {
    val actual =
        onAllNodes(
            androidx.compose.ui.test
                .hasTestTag(tag),
        ).fetchSemanticsNodes().size
    assertEquals(expected, actual)
}
