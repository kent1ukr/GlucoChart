package com.kent1ukr.glucochart.core.presentation.sync

import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.data.repository.GraphResult
import com.kent1ukr.glucochart.core.data.repository.RefreshResult
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.Trend
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.domain.alert.SignalLossCause
import com.kent1ukr.glucochart.core.presentation.session.RenewResult
import com.kent1ukr.glucochart.core.testing.FakeAlertSink
import com.kent1ukr.glucochart.core.testing.FakeLogbookRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GlucoseRefreshLoopTest {

    /** Virtual time, plus [sleptMillis] that only the sleep-aware clock sees (like elapsedRealtime). */
    private class FakeClock(private val scope: TestScope) : Clock {
        var sleptMillis = 0L
        override fun elapsedMillis() = scope.testScheduler.currentTime + sleptMillis
        override fun currentTimeMillis() = WALL_START + elapsedMillis()
    }

    private class FakeRepository(
        private val clock: FakeClock,
        var answer: (nowWall: Long) -> RefreshResult = { RefreshResult.NoData },
    ) : GlucoseRepository {
        val fetches = mutableListOf<Long>()
        override val latest = MutableStateFlow<GlucoseReading?>(null)
        // Like the real repository: an updated reading becomes the stored latest one.
        var latestReading: GlucoseReading? = null
        override suspend fun latestOnce(): GlucoseReading? = latestReading
        var graphAnswer: () -> GraphResult = { GraphResult.NoData }
        var graphLoads = 0
        override suspend fun loadGraph(): GraphResult { graphLoads++; return graphAnswer() }
        override suspend fun storedGraph(sinceMillis: Long): GlucoseGraph? = null
        override suspend fun refresh(): RefreshResult {
            fetches += clock.elapsedMillis()
            return answer(clock.currentTimeMillis()).also { if (it is RefreshResult.Updated) store(it.reading) }
        }

        /** What the loop's own refresh does, and also the complication's or the app's fetch. */
        fun store(reading: GlucoseReading) {
            latestReading = reading
            latest.value = reading
        }
    }

    private fun updated(measuredAtWall: Long, patientId: String = "p") = RefreshResult.Updated(
        GlucoseReading(
            patientId = patientId, timestampMillis = measuredAtWall, valueMgDl = 100.0, value = 100.0,
            unit = GlucoseUnit.MG_DL, trend = Trend.STABLE, isHigh = false, isLow = false,
        )
    )

    private class FakeAlarm : WakeUpAlarm {
        val setTimes = mutableListOf<Long>()
        var cancelled = false
        override fun setAt(elapsedMillis: Long) { setTimes += elapsedMillis }
        override fun cancel() { cancelled = true }
    }

    private val alarm = FakeAlarm()
    private val logbook = FakeLogbookRepository()
    private val alerts = FakeAlertSink()
    private val config = GlucoseRefreshConfig(intervalMillis = 60_000, alignAfterMeasurementMillis = 65_000)

    private var renewal: () -> RenewResult = { RenewResult.NotNow }
    private var renewals = 0
    private var surfaceUpdates = 0

    private fun TestScope.start(
        graph: () -> GraphResult = { GraphResult.NoData },
        answer: (nowWall: Long) -> RefreshResult,
    ): Triple<FakeClock, FakeRepository, GlucoseRefreshLoop> {
        val clock = FakeClock(this)
        val repo = FakeRepository(clock, answer).also { it.graphAnswer = graph }
        val loop = GlucoseRefreshLoop(repo, logbook, { surfaceUpdates++ }, alerts, config, clock, alarm) { renewals++; renewal() }
        backgroundScope.launch { loop.run() }
        runCurrent()
        return Triple(clock, repo, loop)
    }

    private fun TestScope.advance(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    @Test
    fun `a rejected token is renewed and the request repeated in the same round`() = runTest {
        renewal = { RenewResult.Renewed }
        var calls = 0
        val (_, repo, _) = start { if (calls++ == 0) RefreshResult.Unauthorized else RefreshResult.NoData }
        assertEquals(listOf(0L, 0L), repo.fetches)
        assertEquals(1, renewals)
        assertEquals(1, logbook.checks)
    }

    @Test
    fun `a failed renewal that signs out stops the loop`() = runTest {
        renewal = { RenewResult.SignedOut(SignOutReason.SESSION_EXPIRED) }
        val (_, repo, _) = start { RefreshResult.Unauthorized }
        advance(180_000)
        assertEquals(listOf(0L), repo.fetches)
        assertEquals(0, logbook.checks)
    }

    @Test
    fun `when renewal can't happen now the loop backs off`() = runTest {
        renewal = { RenewResult.NotNow }
        val (_, repo, _) = start { RefreshResult.Unauthorized }
        advance(180_000)
        assertEquals(listOf(0L, 60_000L, 180_000L), repo.fetches)
        assertEquals(3, renewals)
    }

    @Test
    fun `other results don't renew`() = runTest {
        start { RefreshResult.NetworkError }
        advance(60_000)
        assertEquals(0, renewals)
    }

    @Test
    fun `without a reading it requests every 60 seconds`() = runTest {
        val (_, repo, _) = start { RefreshResult.NoData }
        advance(120_000)
        assertEquals(listOf(0L, 60_000L, 120_000L), repo.fetches)
    }

    @Test
    fun `the logbook is checked once per round`() = runTest {
        start { RefreshResult.NoData }
        advance(120_000)
        assertEquals(3, logbook.checks)
    }

    @Test
    fun `the logbook is not checked after sign-out`() = runTest {
        start { RefreshResult.NotSignedIn }
        advance(120_000)
        assertEquals(0, logbook.checks)
    }

    @Test
    fun `first reading moves the next request to measurement plus 65 seconds, then every 60`() = runTest {
        // Measurement taken 20 s before the first response -> next request 45 s later.
        val (_, repo, _) = start { now -> updated(measuredAtWall = now - 20_000) }
        advance(165_000)
        assertEquals(listOf(0L, 45_000L, 105_000L, 165_000L), repo.fetches)
    }

    @Test
    fun `alignment happens only once`() = runTest {
        // Every response is a fresh reading; only the first one sets the schedule.
        val (_, repo, _) = start { now -> updated(measuredAtWall = now - 20_000) }
        advance(45_000 + 59_999)
        assertEquals(listOf(0L, 45_000L), repo.fetches) // no re-alignment to 45 + 45 = 90 s
        advance(1)
        assertEquals(listOf(0L, 45_000L, 105_000L), repo.fetches)
    }

    @Test
    fun `reading older than 65 seconds aligns to the next 60 second step after it`() = runTest {
        // Measured 100 s ago: +65 s is 35 s in the past, so the next step is 25 s from now.
        val (_, repo, _) = start { now -> updated(measuredAtWall = now - 100_000) }
        advance(85_000)
        assertEquals(listOf(0L, 25_000L, 85_000L), repo.fetches)
    }

    @Test
    fun `alignment waits for the first response that has a reading`() = runTest {
        var answers = 0
        val (_, repo, _) = start { now ->
            if (answers++ == 0) RefreshResult.NoData else updated(measuredAtWall = now - 10_000)
        }
        advance(175_000)
        // 0: no data; 60 s: reading 10 s old -> +55 s = 115 s; then every 60 s.
        assertEquals(listOf(0L, 60_000L, 115_000L, 175_000L), repo.fetches)
    }

    @Test
    fun `watch clock behind the server never makes the wait longer than 65 seconds`() = runTest {
        val (_, repo, _) = start { now -> updated(measuredAtWall = now + 30_000) }
        advance(65_000)
        assertEquals(listOf(0L, 65_000L), repo.fetches)
    }

    @Test
    fun `screen-on before the next request is due does not request`() = runTest {
        val (_, repo, loop) = start { RefreshResult.NoData }
        advance(10_000)
        loop.wakeUp(); runCurrent()
        assertEquals(listOf(0L), repo.fetches)
        advance(50_000)
        assertEquals(listOf(0L, 60_000L), repo.fetches)
    }

    @Test
    fun `after sleeping past due requests, screen-on requests once and keeps the schedule`() = runTest {
        val (clock, repo, loop) = start { RefreshResult.NoData }

        // The watch sleeps 150 s: coroutine timers don't advance, the sleep-aware clock does.
        clock.sleptMillis = 150_000
        loop.wakeUp(); runCurrent()
        assertEquals(listOf(0L, 150_000L), repo.fetches) // missed 60 s and 120 s slots: one request

        advance(30_000) // next slot on the original schedule: 180 s
        assertEquals(listOf(0L, 150_000L, 180_000L), repo.fetches)
    }

    @Test
    fun `each wait sets a wake-up alarm for when it ends`() = runTest {
        start { RefreshResult.NoData }
        assertEquals(60_000L, alarm.setTimes.last())
        advance(60_000)
        assertEquals(120_000L, alarm.setTimes.last())
    }

    @Test
    fun `the alarm firing while asleep sends the due request`() = runTest {
        val (clock, repo, loop) = start { RefreshResult.NoData }
        // Asleep: the coroutine timer is stuck, the sleep-aware clock reaches the alarm time.
        clock.sleptMillis = alarm.setTimes.last()
        loop.wakeUp(); runCurrent() // what the alarm's receiver does
        assertEquals(listOf(0L, 60_000L), repo.fetches)
        assertEquals(120_000L, alarm.setTimes.last())
    }

    @Test
    fun `the alarm is also set for a signal-loss check during a long backoff`() = runTest {
        var first = true
        start { now -> if (first) { first = false; updated(now - 20_000) } else RefreshResult.NetworkError }
        advance(lossAt - 1)
        // Backing off for minutes, but the stale threshold comes sooner: the alarm is set for it.
        assertTrue(alarm.setTimes.contains(lossAt))
    }

    @Test
    fun `the alarm is cancelled when the loop stops`() = runTest {
        var signedIn = true
        start { if (signedIn) RefreshResult.NoData else RefreshResult.NotSignedIn }
        signedIn = false
        advance(60_000)
        assertTrue(alarm.cancelled)
    }

    @Test
    fun `reports running until it stops on sign-out`() = runTest {
        var signedIn = true
        val (_, _, loop) = start { if (signedIn) RefreshResult.NoData else RefreshResult.NotSignedIn }
        assertTrue(loop.isRunning)
        signedIn = false
        advance(60_000)
        assertFalse(loop.isRunning)
    }

    @Test
    fun `reports not running once cancelled`() = runTest {
        val clock = FakeClock(this)
        val loop = GlucoseRefreshLoop(FakeRepository(clock) { RefreshResult.NoData }, logbook, {}, alerts, config, clock, alarm) { RenewResult.NotNow }
        assertFalse(loop.isRunning)
        val job = backgroundScope.launch { loop.run() }
        runCurrent()
        assertTrue(loop.isRunning)
        job.cancel()
        runCurrent()
        assertFalse(loop.isRunning)
    }

    @Test
    fun `stops when nobody is signed in`() = runTest {
        var signedIn = true
        val (_, repo, _) = start { if (signedIn) RefreshResult.NoData else RefreshResult.NotSignedIn }
        signedIn = false
        advance(600_000)
        assertEquals(2, repo.fetches.size)
        assertTrue(true)
    }

    // --- Backoff ---

    @Test
    fun `repeated failures wait 1, 2, 4, 8, then 10 minutes`() = runTest {
        val (_, repo, _) = start { RefreshResult.NetworkError }
        advance(60 * 60_000L)
        val gaps = repo.fetches.zipWithNext { a, b -> (b - a) / 60_000 }
        assertEquals(listOf(1L, 2L, 4L, 8L, 10L, 10L, 10L), gaps.take(7))
    }

    @Test
    fun `server errors back off too`() = runTest {
        val (_, repo, _) = start { RefreshResult.Failed(503) }
        advance(180_000)
        assertEquals(listOf(0L, 60_000L, 180_000L), repo.fetches)
    }

    @Test
    fun `a success resets the backoff and realigns to the measurement`() = runTest {
        var failing = true
        val (_, repo, _) = start { now ->
            if (failing) RefreshResult.NetworkError else updated(measuredAtWall = now - 20_000)
        }
        advance(180_000) // fetches at 0, 60 s, 180 s; the next is due at 420 s
        failing = false
        advance(240_000)
        assertEquals(420_000L, repo.fetches.last())
        // Reading 20 s old -> +45 s, then every 60 s.
        advance(105_000)
        assertEquals(listOf(420_000L, 465_000L, 525_000L), repo.fetches.takeLast(3))
    }

    @Test
    fun `Retry-After is honoured`() = runTest {
        val (_, repo, _) = start { RefreshResult.Failed(429, retryAfterMillis = 5 * 60_000L) }
        advance(5 * 60_000L - 1)
        assertEquals(listOf(0L), repo.fetches)
        advance(1)
        assertEquals(listOf(0L, 300_000L), repo.fetches)
    }

    @Test
    fun `Retry-After is capped at 30 minutes`() = runTest {
        val (_, repo, _) = start { RefreshResult.Failed(429, retryAfterMillis = 24 * 3600_000L) }
        advance(30 * 60_000L)
        assertEquals(listOf(0L, 1_800_000L), repo.fetches)
    }

    @Test
    fun `a short Retry-After doesn't shorten the backoff`() = runTest {
        val (_, repo, _) = start { RefreshResult.Failed(429, retryAfterMillis = 1_000) }
        advance(180_000)
        assertEquals(listOf(0L, 60_000L, 180_000L), repo.fetches)
    }

    @Test
    fun `the logbook is skipped while failing`() = runTest {
        start { RefreshResult.NetworkError }
        advance(10 * 60_000L)
        assertEquals(0, logbook.checks)
    }

    @Test
    fun `a returning network ends the wait after a network error`() = runTest {
        val (_, repo, loop) = start { RefreshResult.NetworkError }
        advance(60_000) // second failure; the next is due 2 min later
        advance(10_000)
        loop.networkAvailable(); runCurrent()
        assertEquals(listOf(0L, 60_000L, 70_000L), repo.fetches)
    }

    @Test
    fun `a network callback does nothing after other failures or when all is fine`() = runTest {
        var answer: RefreshResult = RefreshResult.Failed(503)
        val (_, repo, loop) = start { answer }
        advance(10_000)
        loop.networkAvailable(); runCurrent()
        assertEquals(listOf(0L), repo.fetches)

        answer = RefreshResult.NoData
        advance(50_000) // success at 60 s
        advance(10_000)
        loop.networkAvailable(); runCurrent()
        assertEquals(listOf(0L, 60_000L), repo.fetches)
    }

    // --- Signal loss ---

    // The first reading is 20 s old; it turns stale 15 min later: at 880.001 s of virtual time.
    private val lossAt = 15 * 60_000L - 20_000 + 1

    @Test
    fun `signal loss alerts once, on time, when requests succeed but data is old`() = runTest {
        var first = true
        val (_, repo, _) = start { now -> if (first) { first = false; updated(now - 20_000) } else RefreshResult.NoData }
        advance(lossAt - 1)
        assertEquals(emptyList<SignalLossCause>(), alerts.signalLosses)
        advance(1)
        assertEquals(listOf(SignalLossCause.NO_NEW_DATA), alerts.signalLosses)
        advance(60 * 60_000L)
        assertEquals(1, alerts.signalLosses.size)
        assertTrue(repo.fetches.size > 10) // requests go on as usual
    }

    @Test
    fun `during a backoff the alert still comes on time, says the watch is offline, and sends no request`() = runTest {
        var first = true
        val (_, repo, _) = start { now -> if (first) { first = false; updated(now - 20_000) } else RefreshResult.NetworkError }
        advance(lossAt - 1)
        val fetchesBefore = repo.fetches.toList()
        advance(1)
        assertEquals(listOf(SignalLossCause.WATCH_OFFLINE), alerts.signalLosses)
        assertEquals(fetchesBefore, repo.fetches)
    }

    @Test
    fun `fresh data removes the alert, and a later gap alerts again`() = runTest {
        var answer: (Long) -> RefreshResult = { now -> updated(now - 20_000) }
        start { now -> answer(now) }
        answer = { RefreshResult.NoData }
        advance(lossAt)
        assertEquals(1, alerts.signalLosses.size)

        answer = { now -> updated(now - 20_000) }
        advance(60_000)
        assertEquals(1, alerts.restores)

        answer = { RefreshResult.NoData }
        advance(20 * 60_000L)
        assertEquals(2, alerts.signalLosses.size)
    }

    @Test
    fun `a reading stored by another path removes the alert at once, without a request`() = runTest {
        var first = true
        val (clock, repo, _) = start { now -> if (first) { first = false; updated(now - 20_000) } else RefreshResult.NetworkError }
        advance(lossAt)
        assertEquals(listOf(SignalLossCause.WATCH_OFFLINE), alerts.signalLosses)
        val fetches = repo.fetches.toList()

        advance(60_000) // backing off; the complication's own fetch gets through meanwhile
        repo.store(updated(clock.currentTimeMillis() - 5_000).reading)
        runCurrent()

        assertEquals(1, alerts.restores)
        assertEquals(fetches, repo.fetches)
    }

    @Test
    fun `the widgets and tile are redrawn when the alert comes and goes between rounds`() = runTest {
        var first = true
        val (clock, repo, _) = start { now -> if (first) { first = false; updated(now - 20_000) } else RefreshResult.NetworkError }
        advance(lossAt - 1)
        val fetches = repo.fetches.toList()
        val updates = surfaceUpdates
        advance(1)
        assertEquals(updates + 1, surfaceUpdates)

        repo.store(updated(clock.currentTimeMillis() - 5_000).reading)
        runCurrent()
        assertEquals(updates + 2, surfaceUpdates)
        assertEquals(fetches, repo.fetches) // both without a request
    }

    @Test
    fun `stored readings don't wake the loop while no alert is up`() = runTest {
        val (clock, repo, _) = start { RefreshResult.NoData }
        repo.store(updated(clock.currentTimeMillis()).reading)
        advance(30_000)
        assertEquals(listOf(0L), repo.fetches)
        assertEquals(0, alerts.restores)
    }

    @Test
    fun `no alert without any reading`() = runTest {
        start { RefreshResult.NoData }
        advance(60 * 60_000L)
        assertEquals(emptyList<SignalLossCause>(), alerts.signalLosses)
        assertEquals(0, alerts.restores)
    }

    private val loadedGraph = GraphResult.Loaded(
        GlucoseGraph(listOf(updated(WALL_START).reading))
    )

    @Test
    fun `chart history is loaded once per patient`() = runTest {
        var patientId = "p"
        val (_, repo, _) = start(graph = { loadedGraph }) { now -> updated(now - 10_000, patientId) }
        assertEquals(1, repo.graphLoads)
        advance(180_000)
        assertEquals(1, repo.graphLoads) // already stored for this patient

        patientId = "other" // the user switched patients
        advance(60_000)
        assertEquals(2, repo.graphLoads)
    }

    @Test
    fun `a failed history load is tried again after 15 minutes, not every round`() = runTest {
        // Rounds at 0, 55 s, then every 60 s; NoData by default.
        val (_, repo, _) = start { now -> updated(now - 10_000) }
        assertEquals(1, repo.graphLoads)
        advance(14 * 60_000L)
        assertEquals(1, repo.graphLoads)

        repo.graphAnswer = { loadedGraph }
        advance(2 * 60_000L) // the round at 15:55 is the first after 15 minutes
        assertEquals(2, repo.graphLoads)
        advance(30 * 60_000L)
        assertEquals(2, repo.graphLoads)
    }

    @Test
    fun `history is loaded again after a gap in the readings`() = runTest {
        var answer: (Long) -> RefreshResult = { now -> updated(now - 10_000) }
        val (_, repo, _) = start(graph = { loadedGraph }) { now -> answer(now) }
        answer = { RefreshResult.NetworkError }
        advance(30 * 60_000L) // offline for half an hour
        assertEquals(1, repo.graphLoads)

        answer = { now -> updated(now - 10_000) }
        advance(10 * 60_000L) // the backoff is at most 10 minutes
        assertEquals(2, repo.graphLoads)
        advance(5 * 60_000L)
        assertEquals(2, repo.graphLoads)
    }

    @Test
    fun `a gap shorter than 15 minutes needs no history`() = runTest {
        var answer: (Long) -> RefreshResult = { now -> updated(now - 10_000) }
        val (_, repo, _) = start(graph = { loadedGraph }) { now -> answer(now) }
        answer = { RefreshResult.NetworkError }
        advance(120_000) // failed rounds at 55 s and 115 s; the next one is at 235 s
        answer = { now -> updated(now - 10_000) }
        advance(120_000)
        assertEquals(4, repo.fetches.size)
        assertEquals(1, repo.graphLoads)
    }

    @Test
    fun `after a round without data the next reading loads history again`() = runTest {
        // E.g. nobody shared for a while, which deletes the stored readings.
        var answer: (Long) -> RefreshResult = { now -> updated(now - 10_000) }
        val (_, repo, _) = start(graph = { loadedGraph }) { now -> answer(now) }
        answer = { RefreshResult.NoData }
        advance(60_000)
        answer = { now -> updated(now - 10_000) }
        advance(60_000)
        assertEquals(2, repo.graphLoads)
    }

    @Test
    fun `switching back to a patient loads their history again`() = runTest {
        var patientId = "p"
        val (_, repo, _) = start(graph = { loadedGraph }) { now -> updated(now - 10_000, patientId) }
        patientId = "other"
        advance(60_000)
        patientId = "p" // the switch deleted p's readings
        advance(60_000)
        assertEquals(3, repo.graphLoads)
    }

    @Test
    fun `rounds without data don't hurry a failed history load`() = runTest {
        var answer: (Long) -> RefreshResult = { now -> updated(now - 10_000) }
        val (_, repo, _) = start { now -> answer(now) } // history fails (NoData)
        answer = { RefreshResult.NoData }
        advance(60_000)
        answer = { now -> updated(now - 10_000) }
        advance(5 * 60_000L)
        assertEquals(1, repo.graphLoads)
    }

    @Test
    fun `no history load without a reading`() = runTest {
        val (_, repo, _) = start { RefreshResult.NoData }
        advance(120_000)
        assertEquals(0, repo.graphLoads)
    }

    @Test
    fun `an unexpected error fails the round instead of ending the loop`() = runTest {
        var calls = 0
        val (_, repo, loop) = start { if (calls++ == 0) throw IllegalStateException("disk full") else RefreshResult.NoData }
        assertTrue(loop.isRunning)
        assertEquals(0, logbook.checks)
        advance(60_000) // backed off like any failed round
        assertEquals(listOf(0L, 60_000L), repo.fetches)
        assertEquals(1, logbook.checks)
        assertTrue(loop.isRunning)
    }

    private companion object {
        const val WALL_START = 1_800_000_000_000L
    }
}
