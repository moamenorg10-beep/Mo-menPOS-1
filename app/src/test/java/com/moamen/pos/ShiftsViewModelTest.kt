package com.moamen.pos

import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ShiftsViewModelTest : StockTestBase() {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setMainDispatcher() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun activeShiftReflectsOpenShiftFromRepository() =
        runTest(testDispatcher) {
            val shiftId =
                dao.insertShift(
                    Shift(
                        shiftNumber = "ShiftsViewModel test",
                        cashierName = "Test",
                        status = "OPEN",
                    ),
                )
            val viewModel = ShiftsViewModel(ApplicationProvider.getApplicationContext(), PosRepository(dao))

            val activeShift = viewModel.activeShift.first { it?.id == shiftId }

            assertEquals(shiftId, activeShift?.id)
        }
}
