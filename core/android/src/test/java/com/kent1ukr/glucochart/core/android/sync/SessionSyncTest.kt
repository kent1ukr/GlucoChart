package com.kent1ukr.glucochart.core.android.sync

import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.data.repository.GraphResult
import com.kent1ukr.glucochart.core.data.repository.RefreshResult
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.presentation.session.RenewResult
import com.kent1ukr.glucochart.core.testing.FakeAlertSink
import com.kent1ukr.glucochart.core.testing.FakeLogbookRepository
import com.kent1ukr.glucochart.core.testing.FakeSessionRepository
import com.kent1ukr.glucochart.core.testing.testUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionSyncTest {

    private class CountingGlucoseRepository : GlucoseRepository {
        var refreshes = 0
        var answers = ArrayDeque<RefreshResult>()
        override val latest = flowOf<GlucoseReading?>(null)
        override suspend fun latestOnce(): GlucoseReading? = null
        override suspend fun refresh(): RefreshResult { refreshes++; return answers.removeFirstOrNull() ?: RefreshResult.NoData }
        override suspend fun loadGraph(): GraphResult = GraphResult.NoData
        override suspend fun storedGraph(sinceMillis: Long): GlucoseGraph? = null
    }

    private class FakeScheduler(var allowed: Boolean = true) : GlucoseUpdateScheduler {
        var starts = 0
        override fun start(): Boolean { starts++; return allowed }
    }

    private val session = FakeSessionRepository(SessionState.Unknown)
    private val glucose = CountingGlucoseRepository()
    private val logbook = FakeLogbookRepository()
    private val sink = FakeAlertSink()
    private var updates = 0
    private var renewal = RenewResult.NotNow as RenewResult
    private var renewals = 0

    private fun TestScope.startSync(scheduler: FakeScheduler) {
        val scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler))
        SessionSync(session, glucose, logbook, sink, { updates++ }, scheduler, scope) { renewals++; renewal }.start()
    }

    @Test
    fun `starts minute updates on sign-in and clears the surfaces on sign-out`() = runTest {
        val scheduler = FakeScheduler()
        startSync(scheduler)
        assertEquals(0, scheduler.starts) // nothing while the session is still loading

        session.state.value = SessionState.SignedIn(testUser())
        assertEquals(1, scheduler.starts)
        assertEquals(0, glucose.refreshes) // the service does the fetching

        session.state.value = SessionState.SignedIn(testUser()) // same user: no extra work
        assertEquals(1, scheduler.starts)

        // The service stops itself (it watches the session); nothing is started again.
        session.state.value = SessionState.SignedOut
        assertEquals(1, scheduler.starts)
        assertEquals(1, updates) // shows "Sign in" right away
        assertEquals(1, sink.clears) // the previous account's alarms go away
        assertEquals(0, logbook.checks)
    }

    @Test
    fun `the one-off fetch renews a rejected token and fetches again`() = runTest {
        glucose.answers += RefreshResult.Unauthorized
        renewal = RenewResult.Renewed
        startSync(FakeScheduler(allowed = false))
        session.state.value = SessionState.SignedIn(testUser())
        assertEquals(1, renewals)
        assertEquals(2, glucose.refreshes)
    }

    @Test
    fun `the one-off fetch doesn't fetch again when renewal fails`() = runTest {
        glucose.answers += RefreshResult.Unauthorized
        renewal = RenewResult.NotNow
        startSync(FakeScheduler(allowed = false))
        session.state.value = SessionState.SignedIn(testUser())
        assertEquals(1, renewals)
        assertEquals(1, glucose.refreshes)
    }

    @Test
    fun `fetches once itself when the service may not start`() = runTest {
        startSync(FakeScheduler(allowed = false))
        session.state.value = SessionState.SignedIn(testUser())
        assertEquals(1, glucose.refreshes)
        assertEquals(1, updates)
        assertEquals(1, logbook.checks)
    }

    @Test
    fun `a sign-out by the app itself posts the signed-out notice`() = runTest {
        startSync(FakeScheduler())
        session.state.value = SessionState.SignedIn(testUser())
        session.clear(SignOutReason.PASSWORD_CHANGED)
        assertEquals(listOf(SignOutReason.PASSWORD_CHANGED), sink.signOuts)
        assertEquals(1, sink.clears) // the glucose alarms go first
    }

    @Test
    fun `the user's own sign-out posts no notice`() = runTest {
        startSync(FakeScheduler())
        session.state.value = SessionState.SignedIn(testUser())
        session.clear(null)
        assertEquals(emptyList<SignOutReason>(), sink.signOuts)
    }

    @Test
    fun `signing in removes the signed-out notice`() = runTest {
        startSync(FakeScheduler())
        session.state.value = SessionState.SignedIn(testUser())
        assertEquals(1, sink.signOutClears)
    }
}
