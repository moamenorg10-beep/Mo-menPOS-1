package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.UserRole
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.domain.permission.ActionPermissions
import com.moamen.pos.domain.permission.OverrideAuditRecord
import com.moamen.pos.ui.viewmodel.ActionPermissionsViewModel
import com.moamen.pos.ui.viewmodel.OverrideOutcome
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.util.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * المرحلة 2 (صلاحيات العمليات وتجاوز المدير): الفرض داخل الـViewModels نفسها لا في الواجهة. كل اختبار يبني مستخدمين حقيقيين
 * في قاعدة في الذاكرة ويستدعي الـViewModel مباشرة، فيثبت أن الكاشير بلا الصلاحية لا يتجاوزها إلا بموافقة مدير مسجّلة.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ActionPermissionEnforcementTest {
    private lateinit var db: AppDatabase
    private lateinit var viewModels: TestViewModels
    private lateinit var pos: PosViewModel
    private lateinit var session: SessionViewModel
    private lateinit var returns: ReturnsViewModel
    private lateinit var actions: ActionPermissionsViewModel
    private val dispatcher = StandardTestDispatcher()
    private val product = Product(id = 1, name = "قهوة", categoryId = null, price = 10_000L)

    private fun clearAppDatabaseSingleton() {
        val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
        field.isAccessible = true
        field.set(null, null)
    }

    @Before
    fun setup() {
        clearAppDatabaseSingleton()
        val context = ApplicationProvider.getApplicationContext<Context>()
        Dispatchers.setMain(dispatcher)
        viewModels = TestViewModels(context)
        // قاعدة التطبيق نفسها التي يقرأ منها تسجيل الدخول والـViewModels (وليس قاعدة منفصلة لا يراها أحد)
        db = AppDatabase.getDatabaseSync(context)
        pos = viewModels.pos()
        session = viewModels.sessionVm()
        returns = viewModels.returns()
        actions = viewModels.actionPermissions()
    }

    @After
    fun tearDown() {
        TestViewModels.cancelPosViewModels()
        Dispatchers.resetMain()
        db.close()
        clearAppDatabaseSingleton()
    }

    private fun enforce(limitPercent: Int = 0) {
        val settings = viewModels.settings.appSettings
        settings.value = settings.value.copy(enableActionPermissions = true, discountLimitPercent = limitPercent)
    }

    private suspend fun addUser(
        id: Long,
        username: String,
        role: String,
        permissions: Set<ActionPermission>? = null,
        active: Boolean = true,
    ) {
        db.posDao().insertUser(
            User(
                id = id,
                username = username,
                displayName = username,
                passwordHash = PasswordHasher.hash(PASSWORD),
                role = role,
                canAccessReturns = true,
                actionPermissions = permissions?.let { ActionPermissions.serialize(it) },
                isActive = active,
            ),
        )
    }

    // Room والتجزئة يعملان على خيوط حقيقية: advanceUntilIdle وحدها لا تنتظرهما، فنكرّر مع مهلة حتى يتحقق الشرط.
    private fun kotlinx.coroutines.test.TestScope.settleUntil(
        timeoutMillis: Long = 5000,
        condition: () -> Boolean,
    ): Boolean {
        val end = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < end) {
            advanceUntilIdle()
            if (condition()) return true
            Thread.sleep(25)
        }
        advanceUntilIdle()
        return condition()
    }

    private fun kotlinx.coroutines.test.TestScope.loginAs(username: String) {
        session.login(username, PASSWORD) {}
        check(
            settleUntil {
                viewModels.session.currentUser.value
                    ?.username == username
            },
        ) { "login did not finish" }
    }

    private fun kotlinx.coroutines.test.TestScope.approve(
        required: Set<ActionPermission>,
        manager: String = "boss",
        password: String = PASSWORD,
        reason: String = "عميل دائم",
        scope: Long? = null,
    ): OverrideOutcome {
        var outcome: OverrideOutcome? = null
        actions.requestOverride(required, scope, manager, password, reason) { outcome = it }
        settleUntil { outcome != null }
        return requireNotNull(outcome) { "override did not finish" }
    }

    private fun kotlinx.coroutines.test.TestScope.cartWithItem() {
        pos.addToCart(product, playSound = false)
        settleUntil { pos.cart.value.isNotEmpty() }
    }

    @Test
    fun cashierWithoutPriceOverridePermissionCannotChangeThePrice() =
        runTest {
            enforce()
            addUser(10, "cash", UserRole.CASHIER, permissions = emptySet())
            loginAs("cash")
            pos.addToCart(product.copy(priceChangeAllowed = true), playSound = false)
            settleUntil { pos.cart.value.isNotEmpty() }

            assertFalse(
                pos.setPriceOverride(
                    pos.cart.value
                        .single()
                        .lineId,
                    5_000L,
                ),
            )
            assertEquals(
                product.price,
                pos.cart.value
                    .single()
                    .unitEffectivePrice,
            )
        }

    @Test
    fun withTheSwitchOffACashierStillDiscountsAsBefore() =
        runTest {
            addUser(10, "cash", UserRole.CASHIER, permissions = emptySet())
            loginAs("cash")
            cartWithItem()
            assertTrue(pos.setOrderDiscount(DiscountType.PERCENTAGE, 50.0))
        }

    @Test
    fun cashierWithoutDiscountPermissionCannotDiscountEvenThroughTheViewModel() =
        runTest {
            enforce()
            addUser(10, "cash", UserRole.CASHIER, permissions = emptySet())
            loginAs("cash")
            cartWithItem()

            assertFalse(pos.setOrderDiscount(DiscountType.PERCENTAGE, 10.0))
            assertEquals(DiscountType.NONE, pos.orderDiscountType.value)
            assertFalse(
                pos.setItemDiscount(
                    pos.cart.value
                        .single()
                        .lineId,
                    DiscountType.PERCENTAGE,
                    10.0,
                ),
            )
            assertEquals(
                DiscountType.NONE,
                pos.cart.value
                    .single()
                    .itemDiscountType,
            )
        }

    @Test
    fun managerOverrideUnlocksExactlyOneDiscountAndIsAudited() =
        runTest {
            enforce()
            addUser(1, "boss", UserRole.ADMIN)
            addUser(10, "cash", UserRole.CASHIER, permissions = emptySet())
            loginAs("cash")
            cartWithItem()

            assertEquals(OverrideOutcome.APPROVED, approve(setOf(ActionPermission.DISCOUNT_APPLY)))
            assertTrue(pos.setOrderDiscount(DiscountType.PERCENTAGE, 10.0))
            // الإذن استُهلك: خصم ثانٍ يحتاج موافقة جديدة
            assertFalse(
                pos.setItemDiscount(
                    pos.cart.value
                        .single()
                        .lineId,
                    DiscountType.PERCENTAGE,
                    5.0,
                ),
            )

            val rows = db.posDao().getAuditLogByAction(AuditAction.MANAGER_OVERRIDE)
            assertEquals(1, rows.size)
            assertEquals(10L, rows.single().userId)
            val record = OverrideAuditRecord.decode(rows.single().details)
            assertNotNull(record)
            assertEquals(1L, record?.approverId)
            assertEquals(setOf(ActionPermission.DISCOUNT_APPLY), record?.actions)
            assertEquals("عميل دائم", record?.reason)
        }

    @Test
    fun discountAboveTheLimitNeedsAnApproverWhoMayExceedIt() =
        runTest {
            enforce(limitPercent = 20)
            addUser(1, "boss", UserRole.ADMIN)
            addUser(2, "plain", UserRole.CASHIER, permissions = setOf(ActionPermission.DISCOUNT_APPLY))
            addUser(10, "cash", UserRole.CASHIER, permissions = setOf(ActionPermission.DISCOUNT_APPLY))
            loginAs("cash")
            cartWithItem()

            assertTrue(pos.setOrderDiscount(DiscountType.PERCENTAGE, 20.0))
            val needed = actions.missingForOrderDiscount(pos.cart.value, DiscountType.PERCENTAGE, 30.0)
            assertEquals(setOf(ActionPermission.DISCOUNT_LIMIT_OVERRIDE), needed)
            assertFalse(pos.setOrderDiscount(DiscountType.PERCENTAGE, 30.0))

            // مستخدم عادي لا يملك تجاوز الحد فلا يصلح موافقاً
            assertEquals(OverrideOutcome.NOT_AUTHORIZED, approve(needed, manager = "plain"))
            assertEquals(OverrideOutcome.APPROVED, approve(needed))
            assertTrue(pos.setOrderDiscount(DiscountType.PERCENTAGE, 30.0))
            assertEquals(30.0, pos.orderDiscountValue.value, 0.0)
        }

    @Test
    fun overrideRejectsWrongPasswordInactiveApproverAndMissingReason() =
        runTest {
            enforce()
            addUser(1, "boss", UserRole.ADMIN)
            addUser(3, "gone", UserRole.ADMIN, active = false)
            addUser(10, "cash", UserRole.CASHIER, permissions = emptySet())
            loginAs("cash")
            val required = setOf(ActionPermission.DISCOUNT_APPLY)

            assertEquals(OverrideOutcome.INVALID_CREDENTIALS, approve(required, password = "wrong-pass"))
            assertEquals(OverrideOutcome.INVALID_CREDENTIALS, approve(required, manager = "gone"))
            assertEquals(OverrideOutcome.INVALID_CREDENTIALS, approve(required, manager = "nobody"))
            assertEquals(OverrideOutcome.REASON_REQUIRED, approve(required, reason = "  "))
            // لا إذن خرج من أي محاولة مرفوضة
            cartWithItem()
            assertFalse(pos.setOrderDiscount(DiscountType.PERCENTAGE, 10.0))
            assertTrue(db.posDao().getAuditLogByAction(AuditAction.MANAGER_OVERRIDE).isEmpty())
            assertTrue(db.posDao().getAuditLogByAction(AuditAction.MANAGER_OVERRIDE_DENIED).isNotEmpty())
        }

    @Test
    fun overrideNeedsASignedInRequester() =
        runTest {
            enforce()
            addUser(1, "boss", UserRole.ADMIN)
            assertEquals(OverrideOutcome.NOT_SIGNED_IN, approve(setOf(ActionPermission.DISCOUNT_APPLY)))
        }

    @Test
    fun repeatedWrongPasswordsLockTheOverrideButNotTheManagersLogin() =
        runTest {
            enforce()
            addUser(1, "boss", UserRole.ADMIN)
            addUser(10, "cash", UserRole.CASHIER, permissions = emptySet())
            loginAs("cash")
            val required = setOf(ActionPermission.DISCOUNT_APPLY)

            repeat(5) { assertEquals(OverrideOutcome.INVALID_CREDENTIALS, approve(required, password = "wrong-pass")) }
            // حتى كلمة المرور الصحيحة مرفوضة أثناء القفل
            assertEquals(OverrideOutcome.TOO_MANY_ATTEMPTS, approve(required))
            assertEquals(0, session.loginLockSecondsLeft("boss"))
        }

    @Test
    fun anApprovalForOneInvoiceDoesNotCoverAnother() =
        runTest {
            enforce()
            addUser(1, "boss", UserRole.ADMIN)
            addUser(10, "cash", UserRole.CASHIER, permissions = setOf(ActionPermission.SALE_RETURN))
            loginAs("cash")

            assertEquals(OverrideOutcome.APPROVED, approve(setOf(ActionPermission.INVOICE_CANCEL), scope = 5L))
            var message = ""
            returns.cancelOrder(6L, "x") { _, m -> message = m }
            advanceUntilIdle()
            assertTrue("الفاتورة 6 غير مغطاة بالموافقة", message.contains("صلاحية"))

            // الفاتورة 6 رُفضت بشكل متزامن؛ المأذون بها تمرّ لـRoom فيصل ردّها لاحقاً، فنصفّر الرسالة وننتظرها
            message = ""
            returns.cancelOrder(5L, "x") { _, m -> message = m }
            settleUntil { message.isNotEmpty() }
            assertFalse("الفاتورة 5 مغطاة فلا يُرفض بسبب الصلاحية", message.contains("صلاحية تنفيذ"))
        }

    @Test
    fun taxExemptIsAnIndependentPermissionWithOverride() =
        runTest {
            enforce()
            viewModels.settings.appSettings.value =
                viewModels.settings.appSettings.value
                    .copy(enableTaxExemption = true)
            addUser(1, "boss", UserRole.ADMIN)
            addUser(10, "cash", UserRole.CASHIER)
            loginAs("cash")
            cartWithItem()

            assertEquals(com.moamen.pos.ui.viewmodel.TaxExemptOutcome.NOT_ALLOWED, pos.tax.setExempt("دبلوماسي"))
            assertEquals(OverrideOutcome.APPROVED, approve(setOf(ActionPermission.TAX_EXEMPT)))
            assertEquals(com.moamen.pos.ui.viewmodel.TaxExemptOutcome.OK, pos.tax.setExempt("دبلوماسي"))
        }

    @Test
    fun aSupervisorCannotGrantAPermissionTheyDoNotHold() =
        runTest {
            addUser(2, "sup", UserRole.SUPERVISOR)
            loginAs("sup")
            var result: Pair<Boolean, String>? = null
            session.addUser(
                username = "new1",
                displayName = "New",
                password = "Pass1234",
                role = UserRole.CASHIER,
                actionPermissions = ActionPermissions.serialize(setOf(ActionPermission.TAX_EXEMPT)),
            ) { ok, msg -> result = ok to msg }
            advanceUntilIdle()
            assertEquals(false, result?.first)
        }

    private companion object {
        const val PASSWORD = "Pass1234"
    }
}
