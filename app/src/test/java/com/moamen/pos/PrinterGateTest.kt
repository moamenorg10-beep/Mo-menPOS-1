package com.moamen.pos

import com.moamen.pos.util.PrinterGate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PrinterGateTest {
    @Test
    fun jobsForSamePrinterDoNotOverlapAndWaitForPrinting() =
        runTest {
            val events = mutableListOf<String>()
            val starts = mutableListOf<Long>()
            val clock = { currentTime * 1_000_000 }
            listOf("receipt", "kitchen").forEach { name ->
                launch {
                    PrinterGate.send("test:same", 40_000, clock) {
                        starts += currentTime
                        events += "start $name"
                        delay(100)
                        events += "end $name"
                        Result.success(Unit)
                    }
                }
            }
            testScheduler.advanceUntilIdle()
            assertEquals(listOf("start receipt", "end receipt", "start kitchen", "end kitchen"), events)
            assertTrue(starts[1] - starts[0] >= PrinterGate.busyMillis(40_000))
        }

    @Test
    fun differentPrintersDoNotWaitForEachOther() =
        runTest {
            val starts = mutableListOf<Long>()
            val clock = { currentTime * 1_000_000 }
            listOf("test:a", "test:b").forEach { target ->
                launch {
                    PrinterGate.send(target, 40_000, clock) {
                        starts += currentTime
                        delay(100)
                        Result.success(Unit)
                    }
                }
            }
            testScheduler.advanceUntilIdle()
            assertEquals(listOf(0L, 0L), starts)
        }
}
