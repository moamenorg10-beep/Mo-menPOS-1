package com.moamen.pos

import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.ui.viewmodel.SessionState
import com.moamen.pos.ui.viewmodel.SessionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModelTest : StockTestBase() {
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
    fun currentUserIsSharedFromSessionState() =
        runTest(testDispatcher) {
            val sessionState = SessionState()
            val viewModel = SessionViewModel(ApplicationProvider.getApplicationContext(), PosRepository(dao), sessionState)
            val user = User(username = "session", displayName = "Session", passwordHash = "test")

            sessionState.currentUser.value = user

            assertEquals(user, viewModel.currentUser.value)
        }
}
