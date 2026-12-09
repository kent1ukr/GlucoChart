package com.kent1ukr.glucochart.phone.ui

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.kent1ukr.glucochart.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.glucochart.phone.widget.GlucoseChartWidget
import com.kent1ukr.glucochart.phone.widget.GlucoseWidget
import com.kent1ukr.glucochart.phone.widget.WidgetData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Redraws the home-screen widgets from the stored data: after each refresh round, on sign-in and
 * sign-out, and on a patient change. No periodic widget updates otherwise.
 */
class PhoneSurfaceUpdater(
    context: Context,
    private val applicationScope: CoroutineScope,
) : GlucoseSurfaceUpdater {
    private val appContext = context.applicationContext

    override fun requestUpdateAll() {
        // Running widget sessions reload on this; updateAll starts the ones that aren't running.
        WidgetData.refreshed()
        applicationScope.launch {
            try {
                // Does nothing for a widget type that isn't placed anywhere.
                GlucoseWidget().updateAll(appContext)
                GlucoseChartWidget().updateAll(appContext)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Widget update failed", e)
            }
        }
    }

    private companion object {
        const val TAG = "GlucoseWidgets"
    }
}
