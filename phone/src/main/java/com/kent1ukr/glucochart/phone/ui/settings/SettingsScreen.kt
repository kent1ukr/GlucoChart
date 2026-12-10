package com.kent1ukr.glucochart.phone.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kent1ukr.glucochart.core.android.R as CoreR
import com.kent1ukr.glucochart.core.presentation.settings.SettingsViewModel
import com.kent1ukr.glucochart.phone.BuildConfig
import com.kent1ukr.glucochart.phone.R
import com.kent1ukr.glucochart.phone.settings.ThemeMode
import com.kent1ukr.glucochart.phone.settings.ThemeViewModel
import com.kent1ukr.glucochart.phone.ui.components.PhonePreviews
import com.kent1ukr.glucochart.phone.ui.components.PhoneTopBar
import com.kent1ukr.glucochart.phone.ui.components.SectionHeader
import com.kent1ukr.glucochart.phone.ui.theme.GlucoChartTheme
import org.koin.compose.viewmodel.koinViewModel

const val SIGN_OUT_CONFIRM_TAG = "sign_out_confirm"

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onPatientClick: () -> Unit,
    onSignedOut: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
    themeViewModel: ThemeViewModel = koinViewModel(),
) {
    val patientName by viewModel.patientName.collectAsStateWithLifecycle()
    val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
    SettingsScreen(
        patientName = patientName,
        themeMode = themeMode,
        onThemeSelected = themeViewModel::select,
        onPatientClick = onPatientClick,
        onSignOutConfirmed = {
            viewModel.signOut()
            onSignedOut()
        },
        onBack = onBack,
    )
}

@Composable
fun SettingsScreen(
    patientName: String?,
    themeMode: ThemeMode,
    onThemeSelected: (ThemeMode) -> Unit,
    onPatientClick: () -> Unit,
    onSignOutConfirmed: () -> Unit,
    onBack: () -> Unit,
) {
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = { PhoneTopBar(title = stringResource(R.string.settings_label), onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SectionHeader(stringResource(R.string.settings_account_title))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_patient_label)) },
                supportingContent = { Text(patientName ?: stringResource(R.string.no_value)) },
                trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
                modifier = Modifier.clickable(role = Role.Button, onClick = onPatientClick),
            )
            OutlinedButton(
                onClick = { confirmSignOut = true },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.sign_out_label))
            }

            SectionHeader(stringResource(R.string.theme_title))
            // One group so TalkBack reads "1 of 3" and announces the selected option.
            Column(Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    ThemeOption(
                        label = stringResource(mode.labelRes()),
                        selected = mode == themeMode,
                        onClick = { onThemeSelected(mode) },
                    )
                }
            }

            SectionHeader(stringResource(R.string.settings_about_title))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_version_label)) },
                supportingContent = { Text(BuildConfig.VERSION_NAME) },
            )
            val uriHandler = LocalUriHandler.current
            val privacyUrl = stringResource(CoreR.string.privacy_policy_url)
            ListItem(
                headlineContent = { Text(stringResource(CoreR.string.privacy_policy_label)) },
                trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
                // No browser on the device: nothing to open, so the tap does nothing.
                modifier = Modifier.clickable(role = Role.Button) { runCatching { uriHandler.openUri(privacyUrl) } },
            )
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(stringResource(R.string.sign_out_confirm_title)) },
            text = { Text(stringResource(R.string.sign_out_confirm_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSignOut = false
                        onSignOutConfirmed()
                    },
                    modifier = Modifier.testTag(SIGN_OUT_CONFIRM_TAG),
                ) { Text(stringResource(R.string.sign_out_label)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(R.string.cancel_label)) }
            },
        )
    }
}

@Composable
private fun ThemeOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The row handles the click and the semantics; the radio button is only the visual.
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}

private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

@PhonePreviews
@Composable
private fun SettingsScreenPreview() {
    GlucoChartTheme {
        SettingsScreen(
            patientName = "Anna Smith",
            themeMode = ThemeMode.SYSTEM,
            onThemeSelected = {}, onPatientClick = {}, onSignOutConfirmed = {}, onBack = {},
        )
    }
}
