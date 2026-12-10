package com.kent1ukr.glucochart.wear.ui.disclaimer

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.AlertDialog
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Text
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import com.kent1ukr.glucochart.core.android.R
import com.kent1ukr.glucochart.core.android.disclaimer.textRes
import com.kent1ukr.glucochart.core.android.disclaimer.titleRes
import com.kent1ukr.glucochart.core.presentation.disclaimer.Disclaimer
import com.kent1ukr.glucochart.core.presentation.disclaimer.DisclaimerReason
import com.kent1ukr.glucochart.core.presentation.disclaimer.DisclaimerViewModel
import com.kent1ukr.glucochart.wear.R as WearR
import com.kent1ukr.glucochart.wear.ui.privacy.openPrivacyPolicyOnPhone
import com.kent1ukr.glucochart.wear.ui.theme.GlucoChartTheme

/**
 * Shows the disclaimer on screen, if any. Swiping it away closes the app (first start, weekly)
 * or calls [onLeaveSignIn] (before a sign-in).
 */
@Composable
fun Disclaimers(viewModel: DisclaimerViewModel, onLeaveSignIn: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val current = state
    DisclaimerDialog(
        disclaimer = current?.disclaimer,
        onAcknowledge = viewModel::acknowledge,
        onDisagree = {
            // Declining the privacy policy signs out and closes the app, whatever opened the
            // disclaimers.
            viewModel.disagree()
            activity?.finishAndRemoveTask()
        },
        onDismiss = {
            viewModel.dismiss()
            when (current?.reason) {
                DisclaimerReason.OPEN -> activity?.finish()
                DisclaimerReason.SIGN_IN -> onLeaveSignIn()
                null -> Unit
            }
        },
    )
}

/**
 * Hidden when [disclaimer] is null; the dialog animates in and out. Long text scrolls.
 * [onDisagree] is offered only for [Disclaimer.PRIVACY_POLICY].
 */
@Composable
fun DisclaimerDialog(
    disclaimer: Disclaimer?,
    onAcknowledge: () -> Unit,
    onDisagree: () -> Unit,
    onDismiss: () -> Unit,
) {
    // While hiding, the last one stays drawn until the animation ends.
    val shown = disclaimer ?: Disclaimer.PRIVACY_POLICY
    // A new dialog for each one: the same dialog would keep the scroll position, so the next one
    // would open at its bottom, with its button where the user just tapped and its text unread.
    key(shown) { DisclaimerAlert(shown, visible = disclaimer != null, onAcknowledge, onDisagree, onDismiss) }
}

@Composable
private fun DisclaimerAlert(
    shown: Disclaimer,
    visible: Boolean,
    onAcknowledge: () -> Unit,
    onDisagree: () -> Unit,
    onDismiss: () -> Unit,
) {
    val policy = shown == Disclaimer.PRIVACY_POLICY
    val context = LocalContext.current
    AlertDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(shown.titleRes)) },
        text = { Text(stringResource(shown.textRes), textAlign = TextAlign.Center) },
    ) {
        if (policy) {
            item {
                Button(
                    onClick = { openPrivacyPolicyOnPhone(context) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(),
                    border = ButtonDefaults.outlinedButtonBorder(enabled = true),
                    label = { Text(stringResource(R.string.privacy_policy_read)) },
                    secondaryLabel = { Text(stringResource(WearR.string.privacy_policy_on_phone)) },
                )
            }
        }
        // Full-width buttons after the text, not the dialog's edge button: that one cuts
        // "I understand" short on small watches. Reached by scrolling through the text.
        item {
            Button(
                onClick = onAcknowledge,
                modifier = Modifier.fillMaxWidth().testTag(DISCLAIMER_ACKNOWLEDGE_TAG),
            ) {
                Text(stringResource(if (policy) R.string.privacy_policy_acknowledge else R.string.disclaimer_acknowledge))
            }
        }
        if (policy) {
            item {
                Button(
                    onClick = onDisagree,
                    modifier = Modifier.fillMaxWidth().testTag(DISCLAIMER_DISAGREE_TAG),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                ) { Text(stringResource(R.string.privacy_policy_disagree)) }
            }
        }
    }
}

const val DISCLAIMER_ACKNOWLEDGE_TAG = "disclaimer_acknowledge"
const val DISCLAIMER_DISAGREE_TAG = "disclaimer_disagree"

@WearPreviewDevices
@Composable
private fun DisclaimerDialogPreview() {
    GlucoChartTheme { DisclaimerDialog(Disclaimer.PRIVACY_POLICY, onAcknowledge = {}, onDisagree = {}, onDismiss = {}) }
}
