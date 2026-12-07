package com.kent1ukr.cgmprovider.ui.complication

import com.kent1ukr.cgm.core.domain.model.GlucoseGraph
import com.kent1ukr.cgm.core.data.repository.GlucoseRepository
import com.kent1ukr.cgm.core.data.repository.GraphResult
import com.kent1ukr.cgm.core.data.repository.RefreshResult
import com.kent1ukr.cgm.core.domain.model.GlucoseReading
import com.kent1ukr.cgm.core.domain.model.SessionState
import com.kent1ukr.cgmprovider.sync.GlucoseUpdateScheduler
import com.kent1ukr.cgm.core.testing.FakeAlertSink
import com.kent1ukr.cgm.core.testing.FakeLogbookRepository
import com.kent1ukr.cgm.core.testing.FakeSessionRepository
import com.kent1ukr.cgm.core.testing.testUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ComplicationSyncTest {

    private class CountingGlucoseRepository : GlucoseRepository {
        var refreshes = 0
        override val latest = flowOf<GlucoseReading?>(null)
        override suspend fun latestOnce(): GlucoseReading? = null
        override suspend fun refresh(): RefreshResult { refreshes++; return RefreshResult.NoData }
        override suspend fun loadGraph(): GraphResult = GraphResult.NoData
        override suspend fun storedGraph(sinceMillis: Long): GlucoseGraph? = null
    }

    private class FakeScheduler(var allowed: Boolean = true) : GlucoseUpdateScheduler {
        var starts = 0
        var stops = 0
        override fun start(): Boolean { starts++; return allowed }
        override fun stop() { stops++ }
    }

    private val session = FakeSessionRepository(SessionState.Unknown)
    private val glucose = CountingGlucoseRepository()
    private val logbook = FakeLogbookRepository()
    private val sink = FakeAlertSink()
    private var updates = 0

    private fun TestScope.startSync(scheduler: FakeScheduler) {
        val scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler))
        ComplicationSync(session, glucose, logbook, sink, { updates++ }, scheduler, scope).start()
    }

    @Test
    fun `starts minute updates on sign-in and stops them on sign-out`() = runTest {
        val scheduler = FakeScheduler()
        startSync(scheduler)
        assertEquals(0, scheduler.starts) // nothing while the session is still loading

        session.state.value = SessionState.SignedIn(testUser())
        assertEquals(1, scheduler.starts)
        assertEquals(0, glucose.refreshes) // the service does the fetching

        session.state.value = SessionState.SignedIn(testUser()) // same user: no extra work
        assertEquals(1, scheduler.starts)

        session.state.value = SessionState.SignedOut
        assertEquals(1, scheduler.stops)
        assertEquals(1, updates) // shows "Sign in" right away
        assertEquals(1, sink.clears) // the previous account's alarms go away
        assertEquals(0, logbook.checks)
    }

    @Test
    fun `fetches once itself when the service may not start`() = runTest {
        startSync(FakeScheduler(allowed = false))
        session.state.value = SessionState.SignedIn(testUser())
        assertEquals(1, glucose.refreshes)
        assertEquals(1, updates)
        assertEquals(1, logbook.checks)
    }
}
