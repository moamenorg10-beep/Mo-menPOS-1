package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.ui.screens.printer.messageRes
import com.moamen.pos.util.PrintStationRules.Problem
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** كل سبب رفض للمحطة له رسالة حقيقية في strings.xml (مش فاضية). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrintStationProblemMessagesTest {
    @Test
    fun everyProblem_hasANonBlankMessage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Problem.entries.forEach { problem ->
            assertTrue("رسالة ${problem.name}", context.getString(problem.messageRes()).isNotBlank())
        }
    }
}
