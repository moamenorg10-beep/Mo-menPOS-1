package com.moamen.pos.di

import com.moamen.pos.ui.viewmodel.CustomersViewModel
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.ui.viewmodel.OrdersViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.ui.viewmodel.ReportsViewModel
import com.moamen.pos.ui.viewmodel.SessionState
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import org.koin.android.ext.koin.androidApplication
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule =
    module {
        single { AppContainer.create(androidContext()) }
        single { get<AppContainer>().posRepository }
        single { get<AppContainer>().reportRepository }
        single { SessionState() }
        viewModel { PosViewModel(androidApplication(), get(), get()) }
        viewModel { SessionViewModel(get(), get()) }
        viewModel { OrdersViewModel(get()) }
        viewModel { InventoryViewModel(get()) }
        viewModel { ProductsViewModel(get()) }
        viewModel { ShiftsViewModel(get()) }
        viewModel { CustomersViewModel(get(), get<AppContainer>().customerContactsRepository) }
        viewModel { ReportsViewModel(get(), get()) }
        viewModel { SuppliersViewModel(get()) }
    }
