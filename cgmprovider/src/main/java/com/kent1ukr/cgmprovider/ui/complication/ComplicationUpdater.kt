package com.kent1ukr.cgmprovider.ui.complication

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester

fun interface ComplicationUpdater {
    /** Asks every watch face showing our complication to request fresh data. */
    fun requestUpdateAll()
}

class WearComplicationUpdater(context: Context) : ComplicationUpdater {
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
        const val TAG = "ComplicationUpdater"
    }
}
