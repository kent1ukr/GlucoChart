package com.kent1ukr.glucochart.core.presentation.patients

import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.data.repository.GraphResult
import com.kent1ukr.glucochart.core.data.repository.RefreshResult
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.Patient
import com.kent1ukr.glucochart.core.testing.FakePatientRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PatientsViewModelTest {

    private class FakeGlucoseRepository : GlucoseRepository {
        var refreshes = 0
        override val latest = MutableStateFlow<GlucoseReading?>(null)
        override suspend fun latestOnce(): GlucoseReading? = null
        override suspend fun refresh(): RefreshResult { refreshes++; return RefreshResult.NoData }
        override suspend fun loadGraph(): GraphResult = GraphResult.NoData
        override suspend fun storedGraph(sinceMillis: Long): GlucoseGraph? = null
    }

    private val anna = Patient("p1", "Anna", "Smith")
    private val bob = Patient("p2", "Bob", null)
    private val patients = FakePatientRepository()
    private val glucose = FakeGlucoseRepository()
    private var complicationUpdates = 0

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): PatientsViewModel {
        val vm = PatientsViewModel(patients, glucose, { complicationUpdates++ }, backgroundScope)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test
    fun `shows the cached list while loading, then the fresh one`() = runTest {
        patients.patients.value = listOf(anna)
        patients.selectedId.value = "p1"
        val vm = viewModel()
        assertEquals(PatientsUiState(listOf(anna), "p1", LoadStatus.LOADING), vm.uiState.value)

        patients.patients.value = listOf(anna, bob)
        patients.refreshResult.complete(true)

        assertEquals(PatientsUiState(listOf(anna, bob), "p1", LoadStatus.LOADED), vm.uiState.value)
    }

    @Test
    fun `a failed load is reported`() = runTest {
        val vm = viewModel()
        patients.refreshResult.complete(false)
        assertEquals(LoadStatus.FAILED, vm.uiState.value.status)
    }

    @Test
    fun `choosing another patient refreshes glucose and the watch face`() = runTest(UnconfinedTestDispatcher()) {
        patients.selectedId.value = "p1"
        val vm = viewModel()

        vm.select("p2")

        assertEquals("p2", patients.selectedId.value)
        assertEquals(1, glucose.refreshes)
        assertEquals(2, complicationUpdates) // once emptied, once with the new reading
    }

    @Test
    fun `choosing the current patient does nothing`() = runTest(UnconfinedTestDispatcher()) {
        patients.selectedId.value = "p1"
        val vm = viewModel()

        vm.select("p1")

        assertEquals(0, glucose.refreshes)
        assertEquals(0, complicationUpdates)
    }
}
