package com.kent1ukr.glucochart.core.android.disclaimer

import androidx.annotation.StringRes
import com.kent1ukr.glucochart.core.android.R
import com.kent1ukr.glucochart.core.presentation.disclaimer.Disclaimer

/** Shared by the watch and phone dialogs. */
@get:StringRes
val Disclaimer.titleRes: Int
    get() = when (this) {
        Disclaimer.PRIVACY_POLICY -> R.string.privacy_policy_label
        Disclaimer.NOT_MEDICAL -> R.string.disclaimer_not_medical_title
        Disclaimer.UNOFFICIAL -> R.string.disclaimer_unofficial_title
        Disclaimer.LATE_ALERTS -> R.string.disclaimer_late_alerts_title
        Disclaimer.PRIVACY -> R.string.disclaimer_privacy_title
    }

@get:StringRes
val Disclaimer.textRes: Int
    get() = when (this) {
        Disclaimer.PRIVACY_POLICY -> R.string.privacy_policy_text
        Disclaimer.NOT_MEDICAL -> R.string.disclaimer_not_medical_text
        Disclaimer.UNOFFICIAL -> R.string.disclaimer_unofficial_text
        Disclaimer.LATE_ALERTS -> R.string.disclaimer_late_alerts_text
        Disclaimer.PRIVACY -> R.string.disclaimer_privacy_text
    }
