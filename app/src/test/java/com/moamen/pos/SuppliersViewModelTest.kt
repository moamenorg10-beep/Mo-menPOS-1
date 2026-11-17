package com.moamen.pos

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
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
class SuppliersViewModelTest : StockTestBase() {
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
    fun exposesSupplierAndInvoicesForThatSupplier() =
        runTest(testDispatcher) {
            val supplierName = "SuppliersViewModel test"
            val supplierId = dao.insertSupplier(Supplier(name = supplierName))
            val invoiceNumber = "SV-TEST-1"
            dao.insertPurchaseInvoice(
                PurchaseInvoice(
                    invoiceNumber = invoiceNumber,
                    supplierId = supplierId,
                    supplierName = supplierName,
                    totalAmount = 1_000L,
                    paidAmount = 500L,
                ),
            )
            val viewModel = SuppliersViewModel(ApplicationProvider.getApplicationContext<Context>() as Application, PosRepository(dao), LookupRepository(dao))

            val supplier = viewModel.suppliers.first { suppliers -> suppliers.any { it.id == supplierId } }
            val invoices = viewModel.purchaseInvoicesForSupplier(supplierId).first { it.isNotEmpty() }

            assertEquals(supplierName, supplier.single { it.id == supplierId }.name)
            assertEquals(invoiceNumber, invoices.single().invoiceNumber)
        }
}
