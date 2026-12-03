package com.kent1ukr.cgmprovider.ui.main

import com.kent1ukr.cgmprovider.data.local.CredentialsStore
import com.kent1ukr.cgmprovider.domain.model.Credentials
import com.kent1ukr.cgmprovider.domain.model.SessionState
import com.kent1ukr.cgmprovider.ui.FakeSessionRepository
import com.kent1ukr.cgmprovider.ui.testUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private class FakeStore(var saved: Credentials? = Credentials("a@b.c", "pw")) : CredentialsStore {
        override suspend fun load() = saved
        override suspend fun save(credentials: Credentials) { saved = credentials }
        override suspend fun clear() { saved = null }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `maps session states to UI states`() = runTest {
        val session = FakeSessionRepository(SessionState.Unknown)
        val vm = MainViewModel(session, FakeStore())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertEquals(MainUiState.Loading, vm.uiState.value)
        session.state.value = SessionState.SignedOut
        assertEquals(MainUiState.SignedOut, vm.uiState.value)
        session.state.value = SessionState.SignedIn(testUser(firstName = "Anna"))
        assertEquals(MainUiState.SignedIn("Anna"), vm.uiState.value)
    }

    @Test
    fun `greets by email when the first name is missing`() = runTest {
        val session = FakeSessionRepository(SessionState.SignedIn(testUser(firstName = " ", email = "x@y.z")))
        val vm = MainViewModel(session, FakeStore())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertEquals(MainUiState.SignedIn("x@y.z"), vm.uiState.value)
    }

    @Test
    fun `logout clears session and saved credentials`() = runTest {
        val session = FakeSessionRepository(SessionState.SignedIn(testUser()))
        val store = FakeStore()
        val vm = MainViewModel(session, store)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.logout()

        assertTrue(session.cleared)
        assertNull(store.saved)
        assertEquals(MainUiState.SignedOut, vm.uiState.value)
    }
}
