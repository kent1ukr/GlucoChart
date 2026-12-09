package com.kent1ukr.glucochart.core.android.notification

import android.content.Context
import android.content.Intent

/**
 * Opens the app's launcher activity. Shared code doesn't know each app's activity class; the
 * launcher entry is the same activity the user opens the app with.
 */
fun openAppIntent(context: Context): Intent =
    context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?: Intent(Intent.ACTION_MAIN).setPackage(context.packageName)
