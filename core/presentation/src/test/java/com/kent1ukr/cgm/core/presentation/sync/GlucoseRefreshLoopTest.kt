package com.kent1ukr.cgm.core.presentation.sync

import com.kent1ukr.cgm.core.domain.model.GlucoseGraph
import com.kent1ukr.cgm.core.data.repository.GlucoseRepository
import com.kent1ukr.cgm.core.data.repository.GraphResult
import com.kent1ukr.cgm.core.data.repository.RefreshResult
import com.kent1ukr.cgm.core.domain.model.GlucoseReading
import com.kent1ukr.cgm.core.domain.model.GlucoseUnit
import com.kent1ukr.cgm.core.domain.model.Trend
import com.kent1ukr.cgm.core.domain.model.SignOutReason
import com.kent1ukr.cgm.core.presentation.session.RenewResult
import com.kent1ukr.cgm.core.testing.FakeLogbookRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
        override val latest = flowOf<GlucoseReading?>(null)
        override suspend fun latestOnce(): GlucoseReading? = null
        var graphAnswer: () -> GraphResult = { GraphResult.NoData }
        var graphLoads = 0
        override suspend fun loadGraph(): GraphResult { graphLoads++; return graphAnswer() }
        override suspend fun storedGraph(sinceMillis: Long): GlucoseGraph? = null
        override suspend fun refresh(): RefreshResult {
            fetches += clock.elapsedMillis()
            return answer(clock.currentTimeMillis())
        }
    }

    private fun updated(measuredAtWall: Long, patientId: String = "p") = RefreshResult.Updated(
        GlucoseReading(
            patientId = patientId, timestampMillis = measuredAtWall, valueMgDl = 100.0, value = 100.0,
            unit = GlucoseUnit.MG_DL, trend = Trend.STABLE, isHigh = false, isLow = false,
        )
    )

    private val logbook = FakeLogbookRepository()
    private val config = GlucoseRefreshConfig(intervalMillis = 60_000, alignAfterMeasurementMillis = 65_000)

    private var renewal: () -> RenewResult = { RenewResult.NotNow }
    private var renewals = 0

    private fun TestScope.start(answer: (nowWall: Long) -> RefreshResult): Triple<FakeClock, FakeRepository, GlucoseRefreshLoop> {
        val clock = FakeClock(this)
        val repo = FakeRepository(clock, answer)
        val loop = GlucoseRefreshLoop(repo, logbook, {}, config, clock) { renewals++; renewal() }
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
    fun `when renewal can't happen now the schedule goes on`() = runTest {
        renewal = { RenewResult.NotNow }
        val (_, repo, _) = start { RefreshResult.Unauthorized }
        advance(120_000)
        assertEquals(listOf(0L, 60_000L, 120_000L), repo.fetches)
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
    fun `stops when nobody is signed in`() = runTest {
        var signedIn = true
        val (_, repo, _) = start { if (signedIn) RefreshResult.NoData else RefreshResult.NotSignedIn }
        signedIn = false
        advance(600_000)
        assertEquals(2, repo.fetches.size)
        assertTrue(true)
    }

    private val loadedGraph = GraphResult.Loaded(
        GlucoseGraph(listOf(updated(WALL_START).reading))
    )

    @Test
    fun `chart history is loaded once per patient`() = runTest {
        var patientId = "p"
        val (_, repo, _) = start { now -> updated(now - 10_000, patientId) }
        assertEquals(1, repo.graphLoads) // first round; NoData, so not marked as stored
        repo.graphAnswer = { loadedGraph }
        advance(60_000)
        assertEquals(2, repo.graphLoads)
        advance(120_000)
        assertEquals(2, repo.graphLoads) // already stored for this patient

        patientId = "other" // the user switched patients
        advance(60_000)
        assertEquals(3, repo.graphLoads)
    }

    @Test
    fun `a failed history load is retried in the next round`() = runTest {
        val (_, repo, _) = start { now -> updated(now - 10_000) }
        assertEquals(1, repo.graphLoads) // NoData by default
        advance(60_000)
        assertEquals(2, repo.graphLoads)
        repo.graphAnswer = { loadedGraph }
        advance(60_000)
        advance(60_000)
        assertEquals(3, repo.graphLoads)
    }

    @Test
    fun `no history load without a reading`() = runTest {
        val (_, repo, _) = start { RefreshResult.NoData }
        advance(120_000)
        assertEquals(0, repo.graphLoads)
    }

    private companion object {
        const val WALL_START = 1_800_000_000_000L
    }
}
