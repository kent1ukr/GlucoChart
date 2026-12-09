package com.kent1ukr.glucochart.phone.ui.login

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kent1ukr.glucochart.core.presentation.login.LoginError
import com.kent1ukr.glucochart.core.presentation.login.LoginUiState
import com.kent1ukr.glucochart.core.presentation.login.LoginViewModel
import com.kent1ukr.glucochart.phone.R
import com.kent1ukr.glucochart.phone.ui.components.PhonePreviews
import com.kent1ukr.glucochart.phone.ui.components.PhoneTopBar
import com.kent1ukr.glucochart.phone.ui.theme.GlucoChartTheme
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel

const val SIGN_IN_BUTTON_TAG = "sign_in_button"

@Composable
fun LoginRoute(
    onDone: () -> Unit,
    onBack: () -> Unit,
    viewModel: LoginViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LoginScreen(
        state = state,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onRememberMeChange = viewModel::onRememberMeChange,
        onSignIn = viewModel::signIn,
        onDone = onDone,
        onBack = onBack,
    )
}

@Composable
fun LoginScreen(
    state: LoginUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onRememberMeChange: (Boolean) -> Unit,
    onSignIn: () -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit,
) {
    val fieldsEnabled = !state.isLoading && !state.isSignedIn
    var showPassword by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.isSignedIn) {
        if (state.isSignedIn) {
            delay(600)
            onDone()
        }
    }

    Scaffold(
        topBar = { PhoneTopBar(title = stringResource(R.string.sign_in_label), onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Text(
                stringResource(R.string.login_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = state.email,
                onValueChange = onEmailChange,
                label = { Text(stringResource(R.string.login_email_hint)) },
                enabled = fieldsEnabled,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                    autoCorrectEnabled = false,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentType = ContentType.EmailAddress + ContentType.Username },
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                label = { Text(stringResource(R.string.login_password_hint)) },
                enabled = fieldsEnabled,
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showPassword = !showPassword }, enabled = fieldsEnabled) {
                        Text(stringResource(if (showPassword) R.string.login_hide_password else R.string.login_show_password))
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(onDone = { onSignIn() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentType = ContentType.Password },
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(top = 8.dp)
                    .toggleable(
                        value = state.rememberMe,
                        enabled = fieldsEnabled,
                        role = Role.Checkbox,
                        onValueChange = onRememberMeChange,
                    ),
            ) {
                Checkbox(checked = state.rememberMe, onCheckedChange = null, enabled = fieldsEnabled)
                Text(
                    stringResource(R.string.login_remember_me),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            state.error?.let { error ->
                Text(
                    text = error.message(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    // Announced by TalkBack as soon as it appears.
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onSignIn,
                enabled = state.canSubmit && !state.isSignedIn,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(SIGN_IN_BUTTON_TAG),
            ) {
                Text(
                    stringResource(
                        when {
                            state.isSignedIn -> R.string.login_signed_in
                            state.isLoading -> R.string.login_signing_in
                            else -> R.string.login_sign_in
                        }
                    )
                )
            }
        }
    }
}

@Composable
private fun LoginError.message(): String = when (this) {
    is LoginError.WrongRegion -> stringResource(R.string.login_error_region, region)
    is LoginError.Rejected -> stringResource(R.string.login_error_rejected)
    LoginError.TermsNotAccepted -> stringResource(R.string.login_error_terms)
    LoginError.AppVersionTooOld -> stringResource(R.string.login_error_app_version)
    LoginError.SessionExpired -> stringResource(R.string.signed_out_session_expired)
    LoginError.PasswordChanged -> stringResource(R.string.signed_out_password_changed)
    LoginError.Network -> stringResource(R.string.login_error_network)
    LoginError.Unexpected -> stringResource(R.string.login_error_unexpected)
}

@PhonePreviews
@Composable
private fun LoginScreenPreview() {
    GlucoChartTheme {
        LoginScreen(
            state = LoginUiState(email = "user@example.com", password = "secret", error = LoginError.Network),
            onEmailChange = {}, onPasswordChange = {}, onRememberMeChange = {}, onSignIn = {}, onDone = {}, onBack = {},
        )
    }
}
