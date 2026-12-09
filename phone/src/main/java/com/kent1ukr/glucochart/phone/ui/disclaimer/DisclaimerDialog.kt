package com.kent1ukr.glucochart.phone.ui.disclaimer

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kent1ukr.glucochart.core.android.R
import com.kent1ukr.glucochart.core.android.disclaimer.textRes
import com.kent1ukr.glucochart.core.android.disclaimer.titleRes
import com.kent1ukr.glucochart.core.presentation.disclaimer.Disclaimer
import com.kent1ukr.glucochart.core.presentation.disclaimer.DisclaimerReason
import com.kent1ukr.glucochart.core.presentation.disclaimer.DisclaimerViewModel
import com.kent1ukr.glucochart.phone.ui.theme.GlucoChartTheme

/**
 * Shows the disclaimer on screen, if any. Leaving without acknowledging closes the app (first
 * start, weekly) or calls [onLeaveSignIn] (before a sign-in).
 */
@Composable
fun Disclaimers(viewModel: DisclaimerViewModel, onLeaveSignIn: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val current = state ?: return
    DisclaimerDialog(
        disclaimer = current.disclaimer,
        onAcknowledge = viewModel::acknowledge,
        onDismiss = {
            viewModel.dismiss()
            when (current.reason) {
                DisclaimerReason.OPEN -> activity?.finish()
                DisclaimerReason.SIGN_IN -> onLeaveSignIn()
            }
        },
    )
}

@Composable
fun DisclaimerDialog(disclaimer: Disclaimer, onAcknowledge: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        // Back leaves; a tap outside is too easy to make by accident.
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(disclaimer.titleRes)) },
        text = { Text(stringResource(disclaimer.textRes)) },
        confirmButton = {
            TextButton(onClick = onAcknowledge, modifier = Modifier.testTag(DISCLAIMER_ACKNOWLEDGE_TAG)) {
                Text(stringResource(R.string.disclaimer_acknowledge))
            }
        },
    )
}

const val DISCLAIMER_ACKNOWLEDGE_TAG = "disclaimer_acknowledge"

@Preview
@Composable
private fun DisclaimerDialogPreview() {
    GlucoChartTheme { DisclaimerDialog(Disclaimer.UNOFFICIAL, onAcknowledge = {}, onDismiss = {}) }
}
