package com.kent1ukr.glucochart.wear.ui.privacy

import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.kent1ukr.glucochart.core.android.R as CoreR
import com.kent1ukr.glucochart.wear.R

private const val TAG = "PrivacyPolicy"

/**
 * Opens the privacy policy in the paired phone's browser; watches usually have none. A short
 * message says whether it reached the phone.
 */
fun openPrivacyPolicyOnPhone(context: Context) {
    val app = context.applicationContext
    val intent = Intent(Intent.ACTION_VIEW, app.getString(CoreR.string.privacy_policy_url).toUri())
        .addCategory(Intent.CATEGORY_BROWSABLE)
    val sent = try {
        RemoteActivityHelper(app).startRemoteActivity(intent)
    } catch (e: Exception) {
        Log.w(TAG, "Opening the privacy policy on the phone failed", e)
        Toast.makeText(app, R.string.privacy_policy_no_phone, Toast.LENGTH_LONG).show()
        return
    }
    sent.addListener(
        {
            val message = try {
                sent.get()
                R.string.privacy_policy_opened
            } catch (e: Exception) {
                Log.w(TAG, "Opening the privacy policy on the phone failed", e)
                R.string.privacy_policy_no_phone
            }
            Toast.makeText(app, message, Toast.LENGTH_LONG).show()
        },
        ContextCompat.getMainExecutor(app),
    )
}
