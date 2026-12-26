package com.moamen.pos

import android.app.Application
import android.content.Context
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.User
import com.moamen.pos.di.AppContainer
import com.moamen.pos.ui.viewmodel.ActionPermissionsViewModel
import com.moamen.pos.ui.viewmodel.CartState
import com.moamen.pos.ui.viewmodel.CheckoutState
import com.moamen.pos.ui.viewmodel.DataTransferViewModel
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.ui.viewmodel.PartiesViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.PosViewModelDependencies
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import com.moamen.pos.ui.viewmodel.SessionState
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.SettingsState
import com.moamen.pos.ui.viewmodel.SettingsViewModel
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.ui.viewmodel.SyncBackupViewModel
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.PrinterConfigManager
import kotlinx.coroutines.cancel
import org.koin.core.context.GlobalContext

/**
 * يبني الـViewModels التي كانت كلها داخل PosViewModel، بنفس [SessionState] و[SettingsState] المشتركَين
 * (كما يفعل Koin في التطبيق)، حتى يرى كل منها المستخدم المسجّل دخوله وإعدادات التطبيق نفسها.
 */
class TestViewModels(
    context: Context,
) {
    private val app = context as Application
    private val container: AppContainer = GlobalContext.get().get()
    val session = SessionState()
    val cartState = CartState()
    val checkoutState = CheckoutState()
    val settings =
        SettingsState(
            AppSettingsManager.getSettings(app),
            PrinterConfigManager.getSettings(app),
        )

    /** مدير نشط في الجلسة مباشرة بلا login غير متزامن: الخصم والإجراءات الحساسة تتطلب مستخدماً نشطاً. */
    fun signInAdmin() {
        session.currentUser.value =
            User(id = 1, username = "admin", displayName = "Admin", passwordHash = "unused", role = "ADMIN", isActive = true)
    }

    fun sessionVm() = SessionViewModel(app, container.posRepository, session, settings)

    fun parties() = PartiesViewModel(app, container.posRepository, container.customerContactsRepository, session, cartState)

    fun syncBackup() = SyncBackupViewModel(app, container.posRepository, container.databaseMaintenance, session, settings)

    fun dataTransfer() = DataTransferViewModel(app, container.posRepository, container.exportRepository, session, settings)

    fun settingsVm() = SettingsViewModel(app, container.posRepository, container.lookupRepository, session, settings, checkoutState)

    fun shifts() = ShiftsViewModel(app, container.posRepository, session, settings)

    fun pos() =
        PosViewModel(
            app,
            PosViewModelDependencies(
                repository = container.posRepository,
                lookups = container.lookupRepository,
                customerContactsRepository = container.customerContactsRepository,
                taxRepository = container.taxRepository,
                pricingRepository = container.pricingRepository,
            ),
            session,
            settings,
            cartState,
            checkoutState,
        ).also { posViewModels += it }

    fun inventory() = InventoryViewModel(container.posRepository, session, settings)

    fun products() = ProductsViewModel(app, container.posRepository, session, settings)

    fun suppliers() = SuppliersViewModel(app, container.posRepository, container.lookupRepository, session, settings)

    fun returns() = ReturnsViewModel(app, container.posRepository, container.lookupRepository, session, settings)

    fun actionPermissions() = ActionPermissionsViewModel(app, container.posRepository, session, settings)

    companion object {
        private val posViewModels = mutableListOf<PosViewModel>()

        /** يوقف مراقبة قاعدة البيانات قبل إغلاقها، حتى لا يتسرب استثناء إلى اختبار لاحق. يُستدعى أول @After. */
        fun cancelPosViewModels() {
            posViewModels.forEach { it.viewModelScope.cancel() }
            posViewModels.clear()
        }
    }
}

/** نسخة مستقلة بحالة جديدة وحاوية Koin الحالية، لاختبارات الشاشات. */
fun standalonePosViewModel(app: Application) =
    GlobalContext.get().get<AppContainer>().let { container ->
        PosViewModel(
            app,
            PosViewModelDependencies(
                repository = container.posRepository,
                lookups = container.lookupRepository,
                customerContactsRepository = container.customerContactsRepository,
                taxRepository = container.taxRepository,
                pricingRepository = container.pricingRepository,
            ),
            SessionState(),
            SettingsState(AppSettingsManager.getSettings(app), PrinterConfigManager.getSettings(app)),
            CartState(),
            CheckoutState(),
        )
    }
