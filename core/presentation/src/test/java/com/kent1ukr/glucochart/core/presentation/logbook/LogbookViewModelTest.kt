package com.kent1ukr.glucochart.core.presentation.logbook

import com.kent1ukr.glucochart.core.data.repository.LogbookRepository
import com.kent1ukr.glucochart.core.data.repository.LogbookResult
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.LogbookEntry
import com.kent1ukr.glucochart.core.domain.model.LogbookEntryKind
import com.kent1ukr.glucochart.core.domain.model.Trend
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class LogbookViewModelTest {

    private class FakeRepository : LogbookRepository {
        val result = CompletableDeferred<LogbookResult>()
        override suspend fun load(): LogbookResult = result.await()
        override suspend fun checkForNewEntries(): List<LogbookEntry> = emptyList()
    }

    private fun entry(utc: String, kind: LogbookEntryKind = LogbookEntryKind.READING) = LogbookEntry(
        GlucoseReading("p", Instant.parse(utc).toEpochMilli(), 100.0, 5.6, GlucoseUnit.MMOL_L, Trend.STABLE, false, false),
        kind,
    )

    private val repository = FakeRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `groups by local day, newest day and newest entry first`() {
        val amsterdam = ZoneId.of("Europe/Amsterdam")
        val entries = listOf(
            entry("2026-12-04T22:30:00Z"), // 23:30 on Dec 4 in Amsterdam
            entry("2026-12-05T07:33:00Z", LogbookEntryKind.LOW_ALARM),
            entry("2026-12-04T23:10:00Z"), // 00:10 on Dec 5 in Amsterdam, still Dec 4 in UTC
            entry("2026-12-04T10:00:00Z"),
        )

        val days = groupByDay(entries, amsterdam)

        assertEquals(listOf(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 4)), days.map { it.date })
        assertEquals(
            listOf("2026-12-05T07:33:00Z", "2026-12-04T23:10:00Z"),
            days[0].entries.map { Instant.ofEpochMilli(it.reading.timestampMillis).toString() },
        )
        assertEquals(
            listOf("2026-12-04T22:30:00Z", "2026-12-04T10:00:00Z"),
            days[1].entries.map { Instant.ofEpochMilli(it.reading.timestampMillis).toString() },
        )
        // In UTC the 23:10 entry belongs to Dec 4.
        assertEquals(1, groupByDay(entries, ZoneId.of("UTC"))[0].entries.size)
    }

    @Test
    fun `shows the loader until loaded, then the days`() = runTest {
        val vm = LogbookViewModel(repository)
        assertEquals(LogbookUiState.Loading, vm.uiState.value)

        repository.result.complete(LogbookResult.Loaded(listOf(entry("2026-12-05T12:00:00Z"))))

        assertEquals(1, (vm.uiState.value as LogbookUiState.Loaded).days.size)
    }

    @Test
    fun `no entries or no patient means empty`() = runTest {
        val vm = LogbookViewModel(repository)
        repository.result.complete(LogbookResult.Loaded(emptyList()))
        assertEquals(LogbookUiState.Empty, vm.uiState.value)

        val noPatient = FakeRepository().apply { result.complete(LogbookResult.NoPatient) }
        assertEquals(LogbookUiState.Empty, LogbookViewModel(noPatient).uiState.value)
    }

    @Test
    fun `errors show a message`() = runTest {
        val vm = LogbookViewModel(repository)
        repository.result.complete(LogbookResult.NetworkError)
        assertEquals(LogbookUiState.Error, vm.uiState.value)
    }

    private class CountingRepository : LogbookRepository {
        var loads = 0
        override suspend fun load(): LogbookResult {
            loads++
            return LogbookResult.Loaded(emptyList())
        }
        override suspend fun checkForNewEntries(): List<LogbookEntry> = emptyList()
    }

    @Test
    fun `first opening uses the load from creation`() = runTest {
        val counting = CountingRepository()
        val vm = LogbookViewModel(counting)
        vm.onOpened(1)
        assertEquals(1, counting.loads)
    }

    @Test
    fun `the same token again does not reload, a new one does`() = runTest {
        val counting = CountingRepository()
        val vm = LogbookViewModel(counting)
        vm.onOpened(1)
        vm.onOpened(1) // configuration change
        assertEquals(1, counting.loads)

        vm.onOpened(2) // closed and opened again
        assertEquals(2, counting.loads)
        assertEquals(LogbookUiState.Empty, vm.uiState.value)
    }
}
