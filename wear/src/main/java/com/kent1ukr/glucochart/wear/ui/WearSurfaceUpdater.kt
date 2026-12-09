package com.kent1ukr.glucochart.wear.ui

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.kent1ukr.glucochart.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.glucochart.wear.ui.complication.MainComplicationService
import com.kent1ukr.glucochart.wear.ui.tile.MainTileService

/** Asks the complication and the tile to show the latest stored data. */
class WearSurfaceUpdater(context: Context) : GlucoseSurfaceUpdater {
    private val appContext = context.applicationContext

    private val complications by lazy {
        ComplicationDataSourceUpdateRequester.create(
            appContext,
            ComponentName(appContext, MainComplicationService::class.java),
        )
    }

    private val tiles by lazy { TileService.getUpdater(appContext) }

    override fun requestUpdateAll() {
        Log.d(TAG, "requestUpdateAll")
        complications.requestUpdateAll()
        tiles.requestUpdate(MainTileService::class.java)
    }

    private companion object {
        const val TAG = "GlucoseSurfaceUpdater"
    }
}
