package com.moamen.pos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * خطة صفحة الاستعلامات — المرحلة 8: حارس الصلاحية `canAccessReports` على كل الصفوف. الصفوف الـ53 وأزرار التصدير كلها
 * داخل شاشة واحدة (ReportsScreen)، فيكفي ألا يكون لها باب جانبي: لا يُستدعى ReportsScreen ولا ReportViewerScreen
 * إلا من أماكنهما المعروفة، ويمر المسار `reports` بالحارس في MainActivity، ولا يوجد navigate("reports") مباشر خارجه.
 */
class QueriesPhase8GuardTest {
    private val baseDir = if (File("src/main/java").exists()) File("src/main/java") else File("app/src/main/java")
    private val sources by lazy { baseDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() }

    private fun filesContaining(needle: String): Set<String> =
        sources
            .filter { file ->
                file.readLines().any {
                    it.contains(needle) && !it.trimStart().startsWith("//") &&
                        !it.trimStart().startsWith("*")
                }
            }.map { it.name }
            .toSet()

    @Test
    fun reportsScreenIsOnlyCalledFromMainActivity() {
        assertEquals(setOf("MainActivity.kt", "ReportsScreen.kt"), filesContaining("ReportsScreen("))
    }

    @Test
    fun reportViewerIsOnlyUsedInsideReportsScreen() {
        assertEquals(setOf("ReportViewerScreen.kt", "ReportsScreen.kt"), filesContaining("ReportViewerScreen("))
    }

    @Test
    fun reportsRouteIsGuardedTwice() {
        val main = sources.first { it.name == "MainActivity.kt" }.readText()
        val route = main.substringAfter("composable(\"reports\")").substringBefore("composable(\"returns\")")
        assertTrue("حارس على المسار نفسه", route.contains("canAccessReports"))
        assertTrue("حارس التنقل", main.contains("canAccessReports == true"))
    }

    @Test
    fun noDirectNavigationToReportsBypassingTheGuard() {
        val direct =
            sources.flatMap { file ->
                file.readLines().mapIndexedNotNull { index, line ->
                    if (line.contains("navigate(\"reports\")")) file.name + ":" + (index + 1) else null
                }
            }
        // المسموح: داخل navigateWithPermission فقط (يمرّر المسار كنص ثم يستدعي navigate(route))
        assertTrue("navigate مباشر إلى reports: $direct", direct.isEmpty())
    }
}
