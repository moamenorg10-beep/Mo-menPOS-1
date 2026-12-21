package com.moamen.pos

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.ui.screens.reports.ReportsScreen
import com.moamen.pos.ui.viewmodel.PosViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReportsQueriesPageTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var viewModel: PosViewModel
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
        field.isAccessible = true
        field.set(null, null)
        val context = ApplicationProvider.getApplicationContext<Context>()
        Dispatchers.setMain(testDispatcher)
        viewModel = standalonePosViewModel(context as Application)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun page_shows_period_bar_and_first_section() {
        composeRule.setContent { ReportsScreen(viewModel = viewModel, onBack = {}) }
        composeRule.onNodeWithText("الاستعلامات").assertIsDisplayed()
        composeRule.onNodeWithText("لفترة من").assertIsDisplayed()
        composeRule.onNodeWithTag("report_save_period_button").assertIsDisplayed()
        composeRule.onNodeWithText("المتجر").assertIsDisplayed()
        composeRule.onNodeWithText("عرض حركة المتجر").assertIsDisplayed()
    }

    @Test
    fun built_row_opens_viewer_with_header() {
        // المرحلة 2: صف «عرض حركة المتجر» صار تقريرًا حقيقيًا (لا جدولًا مؤقتًا)؛ نتحقق من فتح العارض وترويسته.
        composeRule.setContent { ReportsScreen(viewModel = viewModel, onBack = {}) }
        composeRule.onNodeWithText("عرض حركة المتجر").performClick()
        composeRule.onNodeWithTag("report_viewer_title").assertIsDisplayed()
        composeRule.onNodeWithTag("report_viewer_content").assertIsDisplayed()
    }
}
