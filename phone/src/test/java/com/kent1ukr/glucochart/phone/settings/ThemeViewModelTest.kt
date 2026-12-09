package com.kent1ukr.glucochart.phone.settings

import android.app.UiModeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ThemeViewModelTest {

    private class FakeThemeSettings(initial: ThemeMode) : ThemeSettings {
        val stored = MutableStateFlow(initial)
        override val themeMode: Flow<ThemeMode> = stored
        override suspend fun setThemeMode(mode: ThemeMode) {
            stored.value = mode
        }
    }

    private val applied = mutableListOf<ThemeMode>()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows the stored choice`() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = ThemeViewModel(FakeThemeSettings(ThemeMode.DARK)) { applied += it }
        backgroundScope.launch { viewModel.themeMode.collect {} }
        assertEquals(ThemeMode.DARK, viewModel.themeMode.value)
        assertEquals(emptyList<ThemeMode>(), applied) // nothing re-applied on open
    }

    @Test
    fun `selecting stores and applies the mode`() = runTest(UnconfinedTestDispatcher()) {
        val settings = FakeThemeSettings(ThemeMode.SYSTEM)
        val viewModel = ThemeViewModel(settings) { applied += it }
        backgroundScope.launch { viewModel.themeMode.collect {} }

        viewModel.select(ThemeMode.LIGHT)

        assertEquals(ThemeMode.LIGHT, settings.stored.value)
        assertEquals(ThemeMode.LIGHT, viewModel.themeMode.value)
        assertEquals(listOf(ThemeMode.LIGHT), applied)
    }

    @Test
    fun `stored values are parsed leniently`() {
        assertEquals(ThemeMode.DARK, DataStoreThemeSettings.parse("DARK"))
        assertEquals(ThemeMode.SYSTEM, DataStoreThemeSettings.parse(null))
        assertEquals(ThemeMode.SYSTEM, DataStoreThemeSettings.parse("SEPIA"))
    }

    @Test
    fun `modes map to the UiModeManager night modes`() {
        assertEquals(UiModeManager.MODE_NIGHT_AUTO, UiModeManagerNightModeApplier.nightModeFor(ThemeMode.SYSTEM))
        assertEquals(UiModeManager.MODE_NIGHT_NO, UiModeManagerNightModeApplier.nightModeFor(ThemeMode.LIGHT))
        assertEquals(UiModeManager.MODE_NIGHT_YES, UiModeManagerNightModeApplier.nightModeFor(ThemeMode.DARK))
    }
}
