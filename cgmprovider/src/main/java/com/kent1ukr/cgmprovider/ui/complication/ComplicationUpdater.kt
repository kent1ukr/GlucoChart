package com.kent1ukr.cgmprovider.ui.complication

import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.kent1ukr.cgm.core.presentation.GlucoseSurfaceUpdater
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester

class WearComplicationUpdater(context: Context) : GlucoseSurfaceUpdater {
    private val requester by lazy {
        ComplicationDataSourceUpdateRequester.create(
            context.applicationContext,
            ComponentName(context.applicationContext, MainComplicationService::class.java),
        )
    }

    override fun requestUpdateAll() {
        Log.d(TAG, "requestUpdateAll")
        requester.requestUpdateAll()
    }

    private companion object {
        const val TAG = "GlucoseSurfaceUpdater"
    }
}
