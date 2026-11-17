package com.moamen.pos

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.ui.viewmodel.ProductsViewModel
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
class ProductsViewModelTest : StockTestBase() {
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
    fun productViewsReflectProductsFromRepository() =
        runTest(testDispatcher) {
            val product = newSimpleProduct(name = "ProductsViewModel test", opening = 2.0)
            val viewModel = ProductsViewModel(ApplicationProvider.getApplicationContext<Context>() as Application, PosRepository(dao))

            val views = viewModel.productViews.first { rows -> rows.any { it.product.id == product.id } }
            val products = viewModel.products.first { rows -> rows.any { it.id == product.id } }

            assertTrue(views.any { it.product.id == product.id })
            assertTrue(products.any { it.id == product.id })
        }
}
