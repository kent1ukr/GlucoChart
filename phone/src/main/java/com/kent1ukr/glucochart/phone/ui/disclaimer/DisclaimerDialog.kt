package com.kent1ukr.glucochart.phone.ui.disclaimer

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
        onDisagree = {
            // Declining the privacy policy signs out and closes the app, whatever opened the
            // disclaimers.
            viewModel.disagree()
            activity?.finishAndRemoveTask()
        },
        onDismiss = {
            viewModel.dismiss()
            when (current.reason) {
                DisclaimerReason.OPEN -> activity?.finish()
                DisclaimerReason.SIGN_IN -> onLeaveSignIn()
            }
        },
    )
}

/** [onDisagree] is offered only for [Disclaimer.PRIVACY_POLICY]. */
@Composable
fun DisclaimerDialog(
    disclaimer: Disclaimer,
    onAcknowledge: () -> Unit,
    onDisagree: () -> Unit,
    onDismiss: () -> Unit,
) {
    val policy = disclaimer == Disclaimer.PRIVACY_POLICY
    AlertDialog(
        // Back leaves; a tap outside is too easy to make by accident.
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(disclaimer.titleRes)) },
        text = {
            if (policy) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(disclaimer.textRes))
                    val uriHandler = LocalUriHandler.current
                    val url = stringResource(R.string.privacy_policy_url)
                    TextButton(
                        // No browser: nothing to open, so the tap does nothing.
                        onClick = { runCatching { uriHandler.openUri(url) } },
                        modifier = Modifier.padding(top = 8.dp),
                    ) { Text(stringResource(R.string.privacy_policy_read)) }
                }
            } else {
                Text(stringResource(disclaimer.textRes))
            }
        },
        confirmButton = {
            TextButton(onClick = onAcknowledge, modifier = Modifier.testTag(DISCLAIMER_ACKNOWLEDGE_TAG)) {
                Text(stringResource(if (policy) R.string.privacy_policy_acknowledge else R.string.disclaimer_acknowledge))
            }
        },
        dismissButton = if (policy) {
            {
                TextButton(onClick = onDisagree, modifier = Modifier.testTag(DISCLAIMER_DISAGREE_TAG)) {
                    Text(stringResource(R.string.privacy_policy_disagree))
                }
            }
        } else {
            null
        },
    )
}

const val DISCLAIMER_ACKNOWLEDGE_TAG = "disclaimer_acknowledge"
const val DISCLAIMER_DISAGREE_TAG = "disclaimer_disagree"

@Preview
@Composable
private fun DisclaimerDialogPreview() {
    GlucoChartTheme { DisclaimerDialog(Disclaimer.PRIVACY_POLICY, onAcknowledge = {}, onDisagree = {}, onDismiss = {}) }
}
