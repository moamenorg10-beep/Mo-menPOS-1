package com.moamen.pos.di

import android.content.Context
import android.os.SystemClock
import com.moamen.pos.data.repository.ImportRepository
import com.moamen.pos.data.repository.KitchenDisplayRepository
import com.moamen.pos.data.repository.PaymentsRepository
import com.moamen.pos.data.repository.StockCountItemsRepository
import com.moamen.pos.data.repository.StockCountReportingRepository
import com.moamen.pos.data.repository.StockCountRepository
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.sync.SyncManager
import com.moamen.pos.ui.viewmodel.ActionPermissionsViewModel
import com.moamen.pos.ui.viewmodel.CartState
import com.moamen.pos.ui.viewmodel.CheckoutState
import com.moamen.pos.ui.viewmodel.CustomerPricingViewModel
import com.moamen.pos.ui.viewmodel.CustomersViewModel
import com.moamen.pos.ui.viewmodel.DataTransferViewModel
import com.moamen.pos.ui.viewmodel.ImportViewModel
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.ui.viewmodel.KitchenDisplayViewModel
import com.moamen.pos.ui.viewmodel.KitchenReadyNotifier
import com.moamen.pos.ui.viewmodel.LoginLockout
import com.moamen.pos.ui.viewmodel.OrdersViewModel
import com.moamen.pos.ui.viewmodel.PartiesViewModel
import com.moamen.pos.ui.viewmodel.PaymentsViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.PosViewModelDependencies
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.ui.viewmodel.PromotionsViewModel
import com.moamen.pos.ui.viewmodel.ReorderViewModel
import com.moamen.pos.ui.viewmodel.ReportsViewModel
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import com.moamen.pos.ui.viewmodel.SessionState
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.SettingsState
import com.moamen.pos.ui.viewmodel.SettingsViewModel
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
import com.moamen.pos.ui.viewmodel.StockCountViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.ui.viewmodel.SyncBackupViewModel
import com.moamen.pos.ui.viewmodel.TaxRatesViewModel
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.LicenseManager
import com.moamen.pos.util.PrinterConfigManager
import org.koin.android.ext.koin.androidApplication
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule =
    module {
        single { AppContainer.create(androidContext()) }
        single { get<AppContainer>().posRepository }
        single { get<AppContainer>().lookupRepository }
        single { get<AppContainer>().customerContactsRepository }
        single { get<AppContainer>().taxRepository }
        single { get<AppContainer>().pricingRepository }
        single { get<AppContainer>().reportRepository }
        single {
            SessionState().also {
                LoginLockout.restore(
                    androidContext().getSharedPreferences("login_lockout", Context.MODE_PRIVATE),
                    it.loginAttempts,
                    SystemClock.elapsedRealtime(),
                )
            }
        }
        single { CartState() }
        single { KitchenReadyNotifier() }
        single { KitchenDisplayRepository(get<AppContainer>().database.posDao()) }
        single { StockCountRepository(get<AppContainer>().database.posDao()) }
        single { StockCountReportingRepository(get<AppContainer>().database.posDao()) }
        single { StockCountItemsRepository(get<AppContainer>().database.posDao()) }
        single { ImportRepository(get<AppContainer>().database.posDao()) }
        single { CheckoutState() }
        single {
            SettingsState(
                AppSettingsManager.getSettings(androidApplication()),
                PrinterConfigManager.getSettings(androidApplication()),
            ).also { settings ->
                LicenseManager.onStateChecked = { settings.licensePlan.value = LicenseManager.planOf(it) }
                SyncManager.get(androidApplication()).planAllowsSync = { settings.features.isIncludedInPlan(FeatureId.SYNC) }
                LicenseManager.check(androidApplication())
            }
        }
        viewModel {
            PosViewModel(
                androidApplication(),
                PosViewModelDependencies(
                    repository = get(),
                    lookups = get(),
                    customerContactsRepository = get(),
                    taxRepository = get(),
                    pricingRepository = get(),
                ),
                get(),
                get(),
                get(),
                get(),
            )
        }
        viewModel { PromotionsViewModel(get(), get(), get(), get()) }
        single { PaymentsRepository(get<AppContainer>().database.posDao()) }
        viewModel { PaymentsViewModel(get(), get()) }
        viewModel { CustomerPricingViewModel(get(), get(), get(), get()) }
        viewModel { ReturnsViewModel(androidApplication(), get(), get<AppContainer>().lookupRepository, get(), get()) }
        viewModel { SessionViewModel(androidApplication(), get(), get(), get()) }
        viewModel { OrdersViewModel(get()) }
        viewModel { ActionPermissionsViewModel(androidApplication(), get(), get(), get()) }
        viewModel { KitchenDisplayViewModel(get(), get(), get(), get(), get()) }
        viewModel { InventoryViewModel(get(), get(), get()) }
        viewModel { StockCountViewModel(get(), get(), get(), get(), get()) }
        viewModel { ReorderViewModel(get(), get(), get()) }
        viewModel { ImportViewModel(get(), get(), get()) }
        viewModel { ProductsViewModel(androidApplication(), get(), get(), get()) }
        viewModel { ShiftsViewModel(androidApplication(), get(), get(), get()) }
        viewModel { CustomersViewModel(get(), get<AppContainer>().customerContactsRepository) }
        viewModel { ReportsViewModel(get(), get()) }
        viewModel {
            PartiesViewModel(
                androidApplication(),
                get(),
                get<AppContainer>().customerContactsRepository,
                get(),
                get(),
            )
        }
        viewModel {
            SyncBackupViewModel(androidApplication(), get(), get<AppContainer>().databaseMaintenance, get(), get())
        }
        viewModel {
            DataTransferViewModel(androidApplication(), get(), get<AppContainer>().exportRepository, get(), get())
        }
        viewModel { SettingsViewModel(androidApplication(), get(), get<AppContainer>().lookupRepository, get(), get(), get()) }
        viewModel { TaxRatesViewModel(androidApplication(), get<AppContainer>().taxRepository, get(), get()) }
        viewModel { SuppliersViewModel(androidApplication(), get(), get<AppContainer>().lookupRepository, get(), get()) }
    }
