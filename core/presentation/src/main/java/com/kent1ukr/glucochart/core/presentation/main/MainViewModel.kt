package com.kent1ukr.glucochart.core.presentation.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.data.repository.GraphResult
import com.kent1ukr.glucochart.core.data.repository.PatientRepository
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.glucochart.core.presentation.sync.Clock
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

sealed interface MainUiState {
    data object Loading : MainUiState
    /** [reason] is set when the app signed out by itself, e.g. after the session expired. */
    data class SignedOut(val reason: SignOutReason? = null) : MainUiState
    /**
     * [name] is whose data is shown: the selected patient, or the account until the patients are
     * known. [nowMillis] ticks while the screen is visible, so an old value turns stale on screen.
     */
    data class SignedIn(val name: String, val graph: GraphUiState, val nowMillis: Long) : MainUiState {
        /** The newest value is too old to show as current; the same rule as the tile's "--". */
        val stale: Boolean
            get() = graph is GraphUiState.Loaded && graph.graph.latest.isStale(nowMillis)
    }
}

sealed interface GraphUiState {
    data object Loading : GraphUiState
    data class Loaded(val graph: GlucoseGraph) : GraphUiState
    data object NoData : GraphUiState
    data object Error : GraphUiState
}

class MainViewModel(
    private val sessionRepository: SessionRepository,
    private val glucoseRepository: GlucoseRepository,
    private val patientRepository: PatientRepository,
    private val clock: Clock,
    private val surfaceUpdater: GlucoseSurfaceUpdater,
) : ViewModel() {

    private val graphState = MutableStateFlow<GraphUiState>(GraphUiState.Loading)
    private var graphJob: Job? = null

    // The time span the graph endpoint returned; live points push the oldest ones out of it.
    private var graphSpanMillis = 0L

    // When a stored reading last loaded a chart that was empty or had failed (wall time).
    private var reloadedForReadingAt: Long? = null

    // Only runs while the screen collects the state (WhileSubscribed below).
    private val now: Flow<Long> = flow {
        while (true) {
            emit(clock.currentTimeMillis())
            delay(TICK_MILLIS)
        }
    }

    val uiState: StateFlow<MainUiState> = combine(
        sessionRepository.state,
        sessionRepository.signOutReason,
        graphState,
        patientRepository.selected.map { it?.displayName },
        now,
    ) { session, reason, graph, patientName, nowMillis ->
        session.toUiState(reason, graph, patientName, nowMillis)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = sessionRepository.state.value.toUiState(
            sessionRepository.signOutReason.value, graphState.value, patientName = null, clock.currentTimeMillis(),
        ),
    )

    init {
        // A sign-in happens on the login screen, without the main screen being started again.
        viewModelScope.launch {
            sessionRepository.state
                .map { (it as? SessionState.SignedIn)?.user?.id }
                .distinctUntilChanged()
                .collect { userId ->
                    if (userId != null) {
                        loadGraph()
                    } else {
                        graphJob?.cancel()
                        graphState.value = GraphUiState.Loading
                    }
                }
        }
        // The first id is the stored or default choice, which the load above already uses; later
        // ones are switches to another patient, whose chart replaces a load still running.
        viewModelScope.launch {
            patientRepository.selectedId
                .filterNotNull()
                .distinctUntilChanged()
                .drop(1)
                .collect { if (sessionRepository.state.value is SessionState.SignedIn) loadGraph(restart = true) }
        }
        // While the app is open, the minute-by-minute updates keep storing new readings.
        viewModelScope.launch {
            glucoseRepository.latest.collect { reading -> if (reading != null) appendLive(reading) }
        }
    }

    /** The app was opened or brought back to the foreground. */
    fun onStart() {
        if (sessionRepository.state.value is SessionState.SignedIn) loadGraph()
    }

    private fun loadGraph(restart: Boolean = false) {
        if (restart) graphJob?.cancel() else if (graphJob?.isActive == true) return
        // No previous chart while loading: an old line next to a fresh value would be misleading.
        graphState.value = GraphUiState.Loading
        graphJob = viewModelScope.launch {
            graphState.value = when (val result = glucoseRepository.loadGraph()) {
                is GraphResult.Loaded -> {
                    // The latest measurement was just stored; show it on the watch face too.
                    surfaceUpdater.requestUpdateAll()
                    graphSpanMillis = result.graph.latest.timestampMillis - result.graph.points.first().timestampMillis
                    GraphUiState.Loaded(result.graph)
                }
                GraphResult.NoData -> GraphUiState.NoData
                else -> GraphUiState.Error
            }
        }
    }

    private fun appendLive(reading: GlucoseReading) {
        val loaded = graphState.value as? GraphUiState.Loaded
        if (loaded == null) {
            reloadForReading()
            return
        }
        val graph = loaded.graph
        if (reading.patientId != graph.latest.patientId || reading.timestampMillis <= graph.latest.timestampMillis) return
        val oldestKept = reading.timestampMillis - graphSpanMillis
        val points = graph.points.filter { it.timestampMillis >= oldestKept } + reading
        graphState.value = GraphUiState.Loaded(graph.copy(points = points))
    }

    /**
     * The minute-by-minute updates stored a reading, so a chart that came back empty or failed can
     * load now. Not more often than [RELOAD_FOR_READING_MILLIS], in case the chart keeps failing.
     */
    private fun reloadForReading() {
        val state = graphState.value
        if (state != GraphUiState.NoData && state != GraphUiState.Error) return
        if (sessionRepository.state.value !is SessionState.SignedIn) return
        val now = clock.currentTimeMillis()
        val last = reloadedForReadingAt
        if (last != null && now - last < RELOAD_FOR_READING_MILLIS) return
        reloadedForReadingAt = now
        loadGraph()
    }

    private fun SessionState.toUiState(
        reason: SignOutReason?,
        graph: GraphUiState,
        patientName: String?,
        nowMillis: Long,
    ): MainUiState = when (this) {
        SessionState.Unknown -> MainUiState.Loading
        SessionState.SignedOut -> MainUiState.SignedOut(reason)
        is SessionState.SignedIn -> MainUiState.SignedIn(patientName ?: user.displayName, graph, nowMillis)
    }

    private companion object {
        val TICK_MILLIS = TimeUnit.SECONDS.toMillis(30)
        val RELOAD_FOR_READING_MILLIS = TimeUnit.MINUTES.toMillis(5)
    }
}
