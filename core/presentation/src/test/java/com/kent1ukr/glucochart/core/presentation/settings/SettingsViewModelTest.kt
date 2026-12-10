package com.kent1ukr.glucochart.core.presentation.settings

import com.kent1ukr.glucochart.core.data.local.CredentialsStore
import com.kent1ukr.glucochart.core.domain.model.Credentials
import com.kent1ukr.glucochart.core.domain.model.Patient
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.presentation.session.AppSignOut
import com.kent1ukr.glucochart.core.testing.FakePatientRepository
import com.kent1ukr.glucochart.core.testing.FakeSessionRepository
import com.kent1ukr.glucochart.core.testing.testUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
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
class SettingsViewModelTest {

    private class FakeStore(var saved: Credentials? = Credentials("a@b.c", "pw")) : CredentialsStore {
        override suspend fun load() = saved
        override suspend fun save(credentials: Credentials) { saved = credentials }
        override suspend fun clear() { saved = null }
    }

    private val session = FakeSessionRepository(SessionState.SignedIn(testUser()))
    private val store = FakeStore()
    private val patients = FakePatientRepository(
        patients = listOf(Patient("p1", "Anna", "Smith"), Patient("p2", "Bob", null)),
        selectedId = "p1",
    )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): SettingsViewModel {
        val vm = SettingsViewModel(AppSignOut(session, store, backgroundScope), patients)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.patientName.collect {} }
        return vm
    }

    @Test
    fun `shows the selected patient's name`() = runTest {
        val vm = viewModel()
        assertEquals("Anna Smith", vm.patientName.value)

        patients.selectedId.value = "p2"
        assertEquals("Bob", vm.patientName.value)
    }

    @Test
    fun `sign out clears session and saved credentials`() = runTest(UnconfinedTestDispatcher()) {
        val vm = viewModel()

        vm.signOut()

        assertTrue(session.cleared)
        assertNull(store.saved)
    }
}
