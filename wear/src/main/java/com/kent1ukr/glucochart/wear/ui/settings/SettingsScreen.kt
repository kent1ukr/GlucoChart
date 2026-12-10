package com.kent1ukr.glucochart.wear.ui.settings

import com.kent1ukr.glucochart.core.presentation.settings.SettingsViewModel
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import com.kent1ukr.glucochart.core.android.R as CoreR
import com.kent1ukr.glucochart.wear.R
import com.kent1ukr.glucochart.wear.ui.privacy.openPrivacyPolicyOnPhone
import com.kent1ukr.glucochart.wear.ui.theme.GlucoChartTheme
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsRoute(
    onPatientClick: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val patientName by viewModel.patientName.collectAsStateWithLifecycle()
    SettingsScreen(
        patientName = patientName,
        onPatientClick = onPatientClick,
        onSignOutConfirmed = {
            viewModel.signOut()
            onLoggedOut()
        },
    )
}

@Composable
fun SettingsScreen(
    patientName: String?,
    onPatientClick: () -> Unit,
    onSignOutConfirmed: () -> Unit,
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(contentPadding = contentPadding, state = listState) {
            item {
                ListHeader(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                ) {
                    Text(stringResource(R.string.settings_label))
                }
            }
            item {
                Button(
                    onClick = onPatientClick,
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    label = { Text(stringResource(R.string.settings_patient_label)) },
                    secondaryLabel = {
                        Text(patientName ?: stringResource(R.string.complication_no_value), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                )
            }
            item {
                Button(
                    onClick = { confirmSignOut = true },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    label = { Text(stringResource(R.string.sign_out_label)) },
                )
            }
            item {
                Button(
                    onClick = { openPrivacyPolicyOnPhone(context) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    label = { Text(stringResource(CoreR.string.privacy_policy_label)) },
                    secondaryLabel = { Text(stringResource(R.string.privacy_policy_on_phone)) },
                )
            }
        }
    }

    AlertDialog(
        visible = confirmSignOut,
        onDismissRequest = { confirmSignOut = false },
        title = { Text(stringResource(R.string.sign_out_confirm_title)) },
        text = { Text(stringResource(R.string.sign_out_confirm_text), textAlign = TextAlign.Center) },
        confirmButton = {
            AlertDialogDefaults.ConfirmButton(
                onClick = {
                    confirmSignOut = false
                    onSignOutConfirmed()
                },
            )
        },
        dismissButton = { AlertDialogDefaults.DismissButton(onClick = { confirmSignOut = false }) },
    )
}

@WearPreviewDevices
@Composable
private fun SettingsScreenPreview() {
    GlucoChartTheme { SettingsScreen(patientName = "Anna Smith", onPatientClick = {}, onSignOutConfirmed = {}) }
}
