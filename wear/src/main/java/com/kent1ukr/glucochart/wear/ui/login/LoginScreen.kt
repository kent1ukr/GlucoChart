package com.kent1ukr.glucochart.wear.ui.login

import com.kent1ukr.glucochart.core.presentation.login.LoginViewModel
import com.kent1ukr.glucochart.core.presentation.login.LoginError
import com.kent1ukr.glucochart.core.presentation.login.LoginUiState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.CheckboxButton
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import com.kent1ukr.glucochart.wear.R
import com.kent1ukr.glucochart.wear.ui.theme.GlucoChartTheme
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun LoginRoute(
    onDone: () -> Unit,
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
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val fieldsEnabled = !state.isLoading && !state.isSignedIn

    LaunchedEffect(state.isSignedIn) {
        if (state.isSignedIn) {
            delay(1_000)
            onDone()
        }
    }

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(
                onClick = onSignIn,
                enabled = state.canSubmit && !state.isSignedIn,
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
        },
    ) { contentPadding ->
        TransformingLazyColumn(contentPadding = contentPadding, state = listState) {
            item {
                ListHeader(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                ) {
                    Text(stringResource(R.string.sign_in_label))
                }
            }
            item {
                WearTextField(
                    value = state.email,
                    onValueChange = onEmailChange,
                    placeholder = stringResource(R.string.login_email_hint),
                    enabled = fieldsEnabled,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                        autoCorrectEnabled = false,
                    ),
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                )
            }
            item {
                WearTextField(
                    value = state.password,
                    onValueChange = onPasswordChange,
                    placeholder = stringResource(R.string.login_password_hint),
                    enabled = fieldsEnabled,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        autoCorrectEnabled = false,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSignIn() }),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                )
            }
            item {
                CheckboxButton(
                    checked = state.rememberMe,
                    onCheckedChange = onRememberMeChange,
                    enabled = fieldsEnabled,
                    label = { Text(stringResource(R.string.login_remember_me)) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                )
            }
            state.error?.let { error ->
                item {
                    Text(
                        text = error.message(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                    )
                }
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

/** Wear Material 3 has no TextField; this is a minimal rounded field on top of BasicTextField. */
@Composable
private fun WearTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    enabled: Boolean,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val colors = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.bodyMedium
    val shape = RoundedCornerShape(50)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        textStyle = textStyle.copy(color = if (enabled) colors.onSurface else colors.onSurfaceVariant),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        modifier = modifier,
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceContainer, shape)
                    .border(1.dp, colors.outlineVariant, shape)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                if (value.isEmpty()) {
                    Text(placeholder, style = textStyle, color = colors.onSurfaceVariant)
                }
                innerTextField()
            }
        },
    )
}

@WearPreviewDevices
@Composable
private fun LoginScreenPreview() {
    GlucoChartTheme {
        LoginScreen(
            state = LoginUiState(email = "user@example.com", password = "secret", rememberMe = true),
            onEmailChange = {},
            onPasswordChange = {},
            onRememberMeChange = {},
            onSignIn = {},
            onDone = {},
        )
    }
}

@WearPreviewDevices
@Composable
private fun LoginScreenErrorPreview() {
    GlucoChartTheme {
        LoginScreen(
            state = LoginUiState(email = "user@example.com", password = "secret", error = LoginError.Network),
            onEmailChange = {},
            onPasswordChange = {},
            onRememberMeChange = {},
            onSignIn = {},
            onDone = {},
        )
    }
}
