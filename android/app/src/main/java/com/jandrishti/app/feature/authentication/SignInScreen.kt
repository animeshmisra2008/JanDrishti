package com.jandrishti.app.feature.authentication

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jandrishti.app.core.designsystem.JdBanner
import com.jandrishti.app.core.designsystem.JdButton
import com.jandrishti.app.core.designsystem.JdCard
import com.jandrishti.app.core.designsystem.JdTextField

@Composable
fun SignInScreen(
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SignInViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.signedIn) {
        if (state.signedIn) onDone()
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                TextButton(
                    onClick = onDone,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        "Continue as guest",
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .padding(top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    Icons.Outlined.Sms,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(32.dp),
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (state.step == SignInStep.PHONE) {
                            "Sign in with mobile number"
                        } else {
                            "Enter verification code"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (state.step == SignInStep.PHONE) {
                            "Required only when you submit a report, support an issue, or edit your profile. Browsing is always open."
                        } else {
                            "We sent a 6-digit SMS code to +91 ${state.phone}."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                JdCard(modifier = Modifier.fillMaxWidth()) {
                    if (state.step == SignInStep.PHONE) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            JdTextField(
                                value = state.phone,
                                onValueChange = viewModel::onPhoneChange,
                                label = "Indian mobile number (+91)",
                                placeholder = "98765 43210",
                                error = state.phoneError,
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Done,
                                onImeAction = viewModel::sendOtp,
                                leadingIcon = Icons.Outlined.PhoneAndroid,
                                maxLength = 10,
                            )
                            Text(
                                text = "10-digit mobile number starting with 6–9 · SMS OTP",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (state.error != null) {
                                JdBanner(
                                    title = "Couldn't send OTP",
                                    body = state.error,
                                    container = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                            JdButton(
                                text = if (state.isLoading) "Sending OTP…" else "Send OTP",
                                onClick = viewModel::sendOtp,
                                loading = state.isLoading,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "+91 ${state.phone}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    TextButton(
                                        onClick = viewModel::changePhone,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Change", color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }

                            if (state.devOtp != null) {
                                JdBanner(
                                    title = "Dev mode OTP: ${state.devOtp}",
                                    body = "Shown only because the backend runs with OTP dev mode enabled.",
                                    container = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    actionLabel = "Autofill",
                                    onAction = viewModel::autofillDevOtp,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Enter 6-digit OTP",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (state.resendSeconds > 0) {
                                    Text(
                                        text = "Resend in ${state.resendSeconds}s",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    TextButton(
                                        onClick = viewModel::resendOtp,
                                        enabled = !state.isLoading,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Resend OTP", color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }

                            OtpBoxes(
                                value = state.otp,
                                onChange = viewModel::onOtpChange,
                                onDone = {
                                    if (state.otp.length == SignInViewModel.OTP_LENGTH) viewModel.verifyOtp()
                                },
                                hasError = state.otpError != null || state.error != null,
                            )

                            val failureText = state.otpError ?: state.error
                            if (failureText != null) {
                                JdBanner(
                                    title = failureText,
                                    container = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }

                            JdButton(
                                text = if (state.isLoading) "Verifying…" else "Verify & continue",
                                onClick = viewModel::verifyOtp,
                                loading = state.isLoading,
                                enabled = state.otp.length == SignInViewModel.OTP_LENGTH,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                Text(
                    text = "By continuing you agree to report genuine civic issues respectfully.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun OtpBoxes(
    value: String,
    onChange: (String) -> Unit,
    onDone: () -> Unit,
    hasError: Boolean,
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Enter 6-digit verification code"
                if (hasError) error("Incorrect or incomplete verification code")
            },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {},
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(6) { index ->
                    val char = value.getOrNull(index)?.toString().orEmpty()
                    val active = index == value.length
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (char.isNotEmpty()) {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (active || hasError) 1.75.dp else 1.dp,
                            color = when {
                                hasError -> MaterialTheme.colorScheme.error
                                active -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outline
                            },
                        ),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = char,
                                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        },
    )
}
