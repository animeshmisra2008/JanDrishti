package com.jandrishti.app.feature.authentication

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jandrishti.app.core.designsystem.JdBanner
import com.jandrishti.app.core.designsystem.JdButton
import com.jandrishti.app.core.designsystem.JdLavender
import com.jandrishti.app.core.designsystem.JdNavy
import com.jandrishti.app.core.designsystem.JdOutline
import com.jandrishti.app.core.designsystem.JdScreenHeader
import com.jandrishti.app.core.designsystem.JdSlate
import com.jandrishti.app.core.designsystem.JdTextField
import com.jandrishti.app.core.designsystem.JdWhite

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        JdScreenHeader(title = "Sign in", onBack = onBack)
        Column(
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(JdLavender),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = JdNavy, modifier = Modifier.size(30.dp))
            }
            Text(
                text = if (state.step == SignInStep.PHONE) "Sign in to JanDrishti" else "Enter the verification code",
                style = MaterialTheme.typography.headlineMedium,
                color = JdNavy,
            )
            Text(
                text = if (state.step == SignInStep.PHONE) {
                    "Use your mobile number to report issues, support neighbours and track your reports."
                } else {
                    "We sent a 6-digit code to +91 ${state.phone}. It expires shortly."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = JdSlate,
            )

            if (state.step == SignInStep.PHONE) {
                JdTextField(
                    value = state.phone,
                    onValueChange = viewModel::onPhoneChange,
                    label = "Mobile number",
                    placeholder = "98765 43210",
                    error = state.phoneError,
                    keyboardType = KeyboardType.Phone,
                    leadingIcon = Icons.Outlined.PhoneAndroid,
                    maxLength = 10,
                )
                Text(
                    text = "Indian mobile numbers start with 6, 7, 8 or 9.",
                    style = MaterialTheme.typography.bodySmall,
                    color = JdSlate,
                )
                if (state.error != null) {
                    JdBanner(title = "Couldn't send OTP", body = state.error, container = com.jandrishti.app.core.designsystem.JdRedSoft, contentColor = com.jandrishti.app.core.designsystem.JdRed)
                }
                JdButton(
                    text = if (state.isLoading) "Sending OTP…" else "Send OTP",
                    onClick = viewModel::sendOtp,
                    loading = state.isLoading,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = JdLavender,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("+91 ${state.phone}", style = MaterialTheme.typography.titleSmall, color = JdNavy)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = viewModel::changePhone) {
                            Text("Change", color = JdNavy)
                        }
                    }
                }

                if (state.devOtp != null) {
                    JdBanner(
                        title = "Dev mode OTP: ${state.devOtp}",
                        body = "Shown only because the backend runs with OTP dev mode enabled.",
                        container = JdLavender,
                        contentColor = JdNavy,
                        actionLabel = "Autofill",
                        onAction = viewModel::autofillDevOtp,
                    )
                }

                OtpBoxes(
                    value = state.otp,
                    onChange = viewModel::onOtpChange,
                    error = state.otpError,
                )
                if (state.error != null) {
                    JdBanner(title = "Verification failed", body = state.error, container = com.jandrishti.app.core.designsystem.JdRedSoft, contentColor = com.jandrishti.app.core.designsystem.JdRed)
                }
                JdButton(
                    text = if (state.isLoading) "Verifying…" else "Verify & continue",
                    onClick = viewModel::verifyOtp,
                    loading = state.isLoading,
                    enabled = state.otp.length == SignInViewModel.OTP_LENGTH,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Didn't receive it?", style = MaterialTheme.typography.bodySmall, color = JdSlate)
                    TextButton(onClick = viewModel::resendOtp, enabled = state.resendSeconds == 0 && !state.isLoading) {
                        Text(
                            text = if (state.resendSeconds > 0) "Resend in ${state.resendSeconds}s" else "Resend OTP",
                            color = if (state.resendSeconds > 0) JdSlate else JdNavy,
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                Text("Continue as guest", color = JdNavy, textAlign = TextAlign.Center)
            }
            Text(
                text = "By continuing you agree to be a respectful neighbour: no abusive content, no fake reports.",
                style = MaterialTheme.typography.bodySmall,
                color = JdSlate,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun OtpBoxes(
    value: String,
    onChange: (String) -> Unit,
    error: String?,
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        cursorBrush = SolidColor(JdNavy),
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(6) { index ->
                    val char = value.getOrNull(index)?.toString().orEmpty()
                    val active = index == value.length
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (char.isNotEmpty()) JdLavender else JdWhite)
                            .then(
                                Modifier.padding(0.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(14.dp),
                            color = if (char.isNotEmpty()) JdLavender else JdWhite,
                            border = BorderStroke(
                                width = if (active) 2.dp else 1.dp,
                                color = if (error != null) {
                                    com.jandrishti.app.core.designsystem.JdRed
                                } else if (active) {
                                    JdNavy
                                } else {
                                    JdOutline
                                },
                            ),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = char,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = JdNavy,
                                )
                            }
                        }
                    }
                }
            }
        },
    )
    if (error != null) {
        Spacer(Modifier.height(6.dp))
        Text(error, style = MaterialTheme.typography.bodySmall, color = com.jandrishti.app.core.designsystem.JdRed)
    }
}
