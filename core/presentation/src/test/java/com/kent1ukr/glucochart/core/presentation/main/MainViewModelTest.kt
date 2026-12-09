package com.kent1ukr.glucochart.core.presentation.main

import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.data.repository.GraphResult
import com.kent1ukr.glucochart.core.data.repository.RefreshResult
import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.Patient
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.domain.model.Trend
import com.kent1ukr.glucochart.core.presentation.sync.Clock
import com.kent1ukr.glucochart.core.testing.FakePatientRepository
import com.kent1ukr.glucochart.core.testing.FakeSessionRepository
import com.kent1ukr.glucochart.core.testing.testUser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    /** Each loadGraph() waits for the test to complete [next]. */
    private class FakeGlucoseRepository : GlucoseRepository {
        var loads = 0
        var next = CompletableDeferred<GraphResult>()
        override val latest = MutableStateFlow<GlucoseReading?>(null)
        override suspend fun latestOnce(): GlucoseReading? = null
        override suspend fun refresh(): RefreshResult = RefreshResult.NoData
        override suspend fun loadGraph(): GraphResult {
            loads++
            return next.await().also { next = CompletableDeferred() }
        }
        override suspend fun storedGraph(sinceMillis: Long): GlucoseGraph? = null
    }

    private val graph = GlucoseGraph(
        listOf(GlucoseReading("p", 0, 173.0, 9.6, GlucoseUnit.MMOL_L, Trend.STABLE, isHigh = false, isLow = false))
    )

    private val patients = FakePatientRepository(selectedId = "p")
    private val glucose = FakeGlucoseRepository()
    private var complicationUpdates = 0

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** Wall time follows the virtual test time, starting at 0 like the test readings. */
    private fun TestScope.clock() = object : Clock {
        override fun elapsedMillis() = testScheduler.currentTime
        override fun currentTimeMillis() = testScheduler.currentTime
    }

    private fun TestScope.viewModel(session: FakeSessionRepository): MainViewModel {
        val vm = MainViewModel(session, glucose, patients, clock()) { complicationUpdates++ }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test
    fun `maps session states to UI states`() = runTest {
        val session = FakeSessionRepository(SessionState.Unknown)
        val vm = viewModel(session)

        assertEquals(MainUiState.Loading, vm.uiState.value)
        session.state.value = SessionState.SignedOut
        assertEquals(MainUiState.SignedOut(), vm.uiState.value)
        session.state.value = SessionState.SignedIn(testUser(firstName = "Anna"))
        assertEquals(MainUiState.SignedIn("Anna", GraphUiState.Loading, nowMillis = 0), vm.uiState.value)
    }

    @Test
    fun `an automatic sign-out carries its reason`() = runTest {
        val session = FakeSessionRepository(SessionState.SignedIn(testUser()))
        val vm = viewModel(session)
        session.clear(SignOutReason.PASSWORD_CHANGED)
        assertEquals(MainUiState.SignedOut(SignOutReason.PASSWORD_CHANGED), vm.uiState.value)
    }

    @Test
    fun `shows the gear while loading, then the chart`() = runTest {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser())))
        assertEquals(GraphUiState.Loading, (vm.uiState.value as MainUiState.SignedIn).graph)

        glucose.next.complete(GraphResult.Loaded(graph))

        assertEquals(GraphUiState.Loaded(graph), (vm.uiState.value as MainUiState.SignedIn).graph)
        assertEquals(1, complicationUpdates)
    }

    @Test
    fun `coming back to the app hides the old chart and loads again`() = runTest {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser())))
        glucose.next.complete(GraphResult.Loaded(graph))

        vm.onStart()

        assertEquals(GraphUiState.Loading, (vm.uiState.value as MainUiState.SignedIn).graph)
        assertEquals(2, glucose.loads)
    }

    @Test
    fun `start during a running load does not load twice`() = runTest {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser())))
        vm.onStart()
        assertEquals(1, glucose.loads)
    }

    @Test
    fun `errors replace the gear with a message`() = runTest {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser())))
        glucose.next.complete(GraphResult.NetworkError)
        assertEquals(GraphUiState.Error, (vm.uiState.value as MainUiState.SignedIn).graph)
    }

    @Test
    fun `nothing is loaded while signed out`() = runTest {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedOut))
        vm.onStart()
        assertEquals(0, glucose.loads)
    }

    @Test
    fun `shows the account by email when the first name is missing and no patient is known`() = runTest {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser(firstName = " ", email = "x@y.z"))))
        assertEquals("x@y.z", (vm.uiState.value as MainUiState.SignedIn).name)
    }

    @Test
    fun `the header names the selected patient and follows a switch`() = runTest {
        patients.patients.value = listOf(Patient("p", "Anna", "K"), Patient("p2", "Bob", null))
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser(firstName = "Account"))))
        assertEquals("Anna K", (vm.uiState.value as MainUiState.SignedIn).name)

        patients.selectedId.value = "p2"
        assertEquals("Bob", (vm.uiState.value as MainUiState.SignedIn).name)
    }

    // --- staleness ---

    @Test
    fun `the value turns stale once it is older than 15 minutes, while the screen is visible`() = runTest {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser())))
        glucose.next.complete(GraphResult.Loaded(graph)) // measured at 0

        assertEquals(false, (vm.uiState.value as MainUiState.SignedIn).stale)
        advanceTimeBy(15 * 60_000L)
        assertEquals(false, (vm.uiState.value as MainUiState.SignedIn).stale) // exactly 15 min is still current
        advanceTimeBy(30_000L + 1) // next tick
        val state = vm.uiState.value as MainUiState.SignedIn
        assertEquals(true, state.stale)
        assertEquals(15 * 60_000L + 30_000L, state.nowMillis)
    }

    @Test
    fun `a fresh reading makes it current again`() = runTest {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser())))
        glucose.next.complete(GraphResult.Loaded(graph))
        advanceTimeBy(20 * 60_000L)
        assertEquals(true, (vm.uiState.value as MainUiState.SignedIn).stale)

        glucose.latest.value = graph.latest.copy(timestampMillis = 20 * 60_000L)
        assertEquals(false, (vm.uiState.value as MainUiState.SignedIn).stale)
    }

    @Test
    fun `no chart means nothing to call stale`() = runTest {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser())))
        glucose.next.complete(GraphResult.NoData)
        advanceTimeBy(60 * 60_000L)
        assertEquals(false, (vm.uiState.value as MainUiState.SignedIn).stale)
    }

    @Test
    fun `signing out drops the chart, so the next sign-in starts with the gear`() = runTest {
        val session = FakeSessionRepository(SessionState.SignedIn(testUser()))
        val vm = viewModel(session)
        glucose.next.complete(GraphResult.Loaded(graph))

        session.state.value = SessionState.SignedOut
        session.state.value = SessionState.SignedIn(testUser(firstName = "Bob"))

        assertEquals(MainUiState.SignedIn("Bob", GraphUiState.Loading, nowMillis = 0), vm.uiState.value)
    }

    // --- patient switch ---

    @Test
    fun `switching patient loads the chart again, even while a load is running`() = runTest {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser())))
        assertEquals(1, glucose.loads)

        patients.selectedId.value = "p2"

        assertEquals(2, glucose.loads)
        assertEquals(GraphUiState.Loading, (vm.uiState.value as MainUiState.SignedIn).graph)
    }

    @Test
    fun `the default choice after sign-in does not load twice`() = runTest {
        patients.selectedId.value = null
        viewModel(FakeSessionRepository(SessionState.SignedIn(testUser())))

        patients.selectedId.value = "p" // the graph load resolved the first patient

        assertEquals(1, glucose.loads)
    }

    // --- live updates ---

    private fun at(minute: Long, value: Double = 7.0) =
        GlucoseReading("p", minute * 60_000, value * 18, value, GlucoseUnit.MMOL_L, Trend.STABLE, isHigh = false, isLow = false)

    /** A 60-minute chart: points at 0, 15, 30, 45, 60 min. */
    private val hourGraph = GlucoseGraph((0L..60L step 15).map { at(it) })

    private fun MainViewModel.loadedGraph() =
        ((uiState.value as MainUiState.SignedIn).graph as GraphUiState.Loaded).graph

    private fun TestScope.loadedViewModel(): MainViewModel {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser())))
        glucose.next.complete(GraphResult.Loaded(hourGraph))
        return vm
    }

    @Test
    fun `a newer stored reading is appended and becomes the latest value`() = runTest {
        val vm = loadedViewModel()

        glucose.latest.value = at(61, value = 9.6)

        val graph = vm.loadedGraph()
        assertEquals(9.6, graph.latest.value, 0.0)
        assertEquals(61 * 60_000L, graph.points.last().timestampMillis)
    }

    @Test
    fun `equal or older readings are ignored`() = runTest {
        val vm = loadedViewModel()

        glucose.latest.value = at(60, value = 9.6) // same measurement as the chart's last point
        glucose.latest.value = at(30, value = 9.6)

        assertEquals(hourGraph, vm.loadedGraph())
    }

    @Test
    fun `the chart keeps its time span by trimming the left side`() = runTest {
        val vm = loadedViewModel()

        // Span is 60 min, so a reading at 61 min keeps only points from 1 min on: 0 min drops out.
        glucose.latest.value = at(61)
        assertEquals(listOf(15L, 30L, 45L, 60L, 61L), vm.loadedGraph().points.map { it.timestampMillis / 60_000 })

        glucose.latest.value = at(80)
        assertEquals(listOf(30L, 45L, 60L, 61L, 80L), vm.loadedGraph().points.map { it.timestampMillis / 60_000 })
    }

    @Test
    fun `another patient's reading is not appended`() = runTest {
        val vm = loadedViewModel()
        glucose.latest.value = at(61).copy(patientId = "p2")
        assertEquals(hourGraph, vm.loadedGraph())
    }

    @Test
    fun `nothing is appended while loading`() = runTest {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser())))

        glucose.latest.value = at(61)
        assertEquals(GraphUiState.Loading, (vm.uiState.value as MainUiState.SignedIn).graph)
        assertEquals(1, glucose.loads)
    }

    @Test
    fun `an empty chart loads again when a reading arrives`() = runTest {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser())))
        glucose.next.complete(GraphResult.NoData)
        assertEquals(GraphUiState.NoData, (vm.uiState.value as MainUiState.SignedIn).graph)

        glucose.latest.value = at(61) // e.g. a new sensor started sending

        assertEquals(2, glucose.loads)
        glucose.next.complete(GraphResult.Loaded(hourGraph))
        assertEquals(hourGraph, vm.loadedGraph())
    }

    @Test
    fun `after an error a reading loads the chart again, at most every 5 minutes`() = runTest {
        val vm = viewModel(FakeSessionRepository(SessionState.SignedIn(testUser())))
        glucose.next.complete(GraphResult.NetworkError)

        glucose.latest.value = at(61)
        assertEquals(2, glucose.loads)
        glucose.next.complete(GraphResult.NetworkError)
        glucose.latest.value = at(62)
        assertEquals(2, glucose.loads)
        assertEquals(GraphUiState.Error, (vm.uiState.value as MainUiState.SignedIn).graph)

        advanceTimeBy(5 * 60_000L)
        glucose.latest.value = at(67)
        assertEquals(3, glucose.loads)
    }
}
