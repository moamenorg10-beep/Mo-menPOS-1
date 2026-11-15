package com.moamen.pos

import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModelTest : StockTestBase() {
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
    fun inventoryListsReflectRepositoryStockData() =
        runTest(testDispatcher) {
            val itemId =
                dao.createStockItemWithOpening(
                    StockItem(
                        name = "InventoryViewModel test",
                        unit = "قطعة",
                        costPerUnitMilli = c(1.0),
                        stockQuantity = q(1.0),
                        minStockAlert = q(5.0),
                    ),
                    q(1.0),
                )
            val viewModel = InventoryViewModel(PosRepository(dao))

            val stock = viewModel.stockItems.first { rows -> rows.any { it.id == itemId } }
            val lowStock = viewModel.lowStockItems.first { rows -> rows.any { it.id == itemId } }

            assertTrue(stock.any { it.id == itemId })
            assertTrue(lowStock.any { it.id == itemId })
        }
}
