package com.starnook.app.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import com.starnook.app.R
import com.starnook.app.data.auth.AuthGateway
import com.starnook.app.data.auth.GoogleCredentialHelper
import com.starnook.app.data.auth.GoogleSignInAttempt
import com.starnook.app.data.auth.OtpChallenge
import com.starnook.app.data.auth.OtpChallengeResult
import com.starnook.app.data.auth.OtpVerificationResult
import com.starnook.app.data.auth.SandboxAuthVerificationManager
import com.starnook.app.domain.model.AuthProvider
import com.starnook.app.domain.model.LinkedAccount
import com.starnook.app.ui.i18n.localizedDisplayName
import com.starnook.app.ui.theme.BrandBrunswick
import com.starnook.app.ui.theme.BrandEmerald
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthFlowStep {
    LANDING,
    ENTER_EMAIL,
    VERIFY_CODE,
}

/**
 * Full-screen Perplexity-inspired authentication flow:
 * - Only exposes working, configured providers (Native Google Account Picker when configured + Email OTP).
 * - Never shows non-functional Phone SMS or Facebook buttons.
 * - Immediately signs users in upon verification; first-time profile customization
 *   is handled via the Instagram-style [ProfileSetupPromptSheet] afterward.
 */
@Composable
fun AuthPromptSheet(
    actionReason: String,
    authGateway: AuthGateway,
    linkedAccounts: List<LinkedAccount>,
    allowGuestSkip: Boolean = false,
    onSwitchAccount: (LinkedAccount) -> Unit,
    onDismiss: () -> Unit,
    onCompleteVerifiedSignIn: (
        provider: AuthProvider,
        displayName: String,
        handle: String,
        identifier: String,
        avatarPath: String?,
        verifiedAtEpochMs: Long,
        isBackendVerified: Boolean,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf(AuthFlowStep.LANDING) }
    var emailInput by remember { mutableStateOf("") }
    var activeChallenge by remember { mutableStateOf<OtpChallenge?>(null) }
    var codeInput by remember { mutableStateOf("") }
    var resendSecondsLeft by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isWorking by remember { mutableStateOf(false) }
    var legalDialogTab by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(step, resendSecondsLeft) {
        if (step == AuthFlowStep.VERIFY_CODE && resendSecondsLeft > 0) {
            delay(1_000L)
            resendSecondsLeft -= 1
        }
    }

    fun deriveNameAndHandle(email: String, suggestedName: String? = null): Pair<String, String> {
        val localPart = email.substringBefore("@").trim()
        val display = suggestedName?.trim()?.takeIf { it.length >= 2 }
            ?: localPart
                .split('.', '_', '-')
                .filter { it.isNotBlank() }
                .joinToString(" ") { part -> part.replaceFirstChar { it.uppercaseChar() } }
                .ifBlank { "StarNook Explorer" }
        val handleCore = localPart.lowercase()
            .replace(Regex("[^a-z0-9._]"), "")
            .take(24)
            .ifBlank { "explorer" }
        return display to "@$handleCore"
    }

    fun sendEmailOtp() {
        if (isWorking) return
        val validated = authGateway.validateIdentifier(AuthProvider.GMAIL, emailInput)
        val normalized = validated.getOrElse {
            errorMessage = it.message ?: context.getString(R.string.auth_email_invalid)
            return
        }
        isWorking = true
        errorMessage = null
        scope.launch {
            when (val res = authGateway.requestVerificationChallenge(AuthProvider.GMAIL, normalized)) {
                is OtpChallengeResult.Sent -> {
                    activeChallenge = res.challenge
                    codeInput = ""
                    resendSecondsLeft = SandboxAuthVerificationManager.RESEND_COOLDOWN_SECONDS
                    step = AuthFlowStep.VERIFY_CODE
                }
                is OtpChallengeResult.RateLimited -> {
                    errorMessage = context.getString(R.string.auth_rate_limited_wait, res.retryAfterSeconds)
                }
                is OtpChallengeResult.BackendUnavailable -> {
                    errorMessage = res.message
                }
                is OtpChallengeResult.Error -> {
                    errorMessage = res.message
                }
            }
            isWorking = false
        }
    }

    fun verifyEmailCode() {
        val challenge = activeChallenge ?: return
        if (isWorking || codeInput.length !in 6..10) return
        isWorking = true
        errorMessage = null
        scope.launch {
            when (val res = authGateway.verifyCode(challenge.challengeId, codeInput)) {
                is OtpVerificationResult.Verified -> {
                    val (name, handle) = deriveNameAndHandle(res.normalizedIdentifier, res.suggestedDisplayName)
                    onCompleteVerifiedSignIn(
                        res.provider,
                        name,
                        handle,
                        res.normalizedIdentifier,
                        null,
                        res.verifiedAtEpochMs,
                        res.isBackendVerified,
                    )
                }
                is OtpVerificationResult.InvalidCode -> {
                    errorMessage = context.resources.getQuantityString(
                        R.plurals.auth_invalid_code_attempts,
                        res.attemptsRemaining,
                        res.attemptsRemaining,
                    )
                }
                OtpVerificationResult.Expired -> {
                    errorMessage = context.getString(R.string.auth_code_expired)
                }
                OtpVerificationResult.TooManyAttempts -> {
                    errorMessage = context.getString(R.string.auth_too_many_attempts)
                }
                is OtpVerificationResult.RateLimited -> {
                    errorMessage = context.getString(R.string.auth_rate_limited_wait, res.retryAfterSeconds)
                }
                is OtpVerificationResult.Error -> {
                    errorMessage = res.message
                }
            }
            isWorking = false
        }
    }

    fun launchNativeGoogleSignIn() {
        if (isWorking) return
        isWorking = true
        errorMessage = null
        scope.launch {
            when (val attempt = GoogleCredentialHelper.requestGoogleAccount(context, authGateway.googleWebClientId)) {
                is GoogleSignInAttempt.Success -> {
                    val payload = attempt.payload
                    when (
                        val verified = authGateway.signInWithGoogleIdToken(
                            idToken = payload.idToken,
                            rawNonce = payload.rawNonce,
                            email = payload.email,
                            displayName = payload.displayName,
                            photoUrl = payload.photoUrl,
                        )
                    ) {
                        is OtpVerificationResult.Verified -> {
                            val (name, handle) = deriveNameAndHandle(
                                verified.normalizedIdentifier,
                                verified.suggestedDisplayName ?: payload.displayName,
                            )
                            onCompleteVerifiedSignIn(
                                AuthProvider.GOOGLE,
                                name,
                                handle,
                                verified.normalizedIdentifier,
                                null,
                                verified.verifiedAtEpochMs,
                                verified.isBackendVerified,
                            )
                        }
                        is OtpVerificationResult.RateLimited -> {
                            errorMessage = context.getString(R.string.auth_rate_limited_wait, verified.retryAfterSeconds)
                        }
                        is OtpVerificationResult.Error -> {
                            errorMessage = verified.message
                        }
                        else -> {
                            errorMessage = context.getString(R.string.auth_google_failed)
                        }
                    }
                }
                GoogleSignInAttempt.Cancelled -> Unit
                is GoogleSignInAttempt.Error -> {
                    errorMessage = attempt.message
                }
            }
            isWorking = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .imePadding()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
            ) {
                when (step) {
                    AuthFlowStep.LANDING -> {
                        // Top bar with circular Close button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(40.dp),
                            ) {
                                IconButton(onClick = onDismiss) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.cd_close),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            if (allowGuestSkip) {
                                TextButton(onClick = onDismiss) {
                                    Text(
                                        text = stringResource(R.string.auth_browse_guest),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            // Centered StarNook emblem (Perplexity-style editorial hero)
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = BrandBrunswick,
                                modifier = Modifier.size(64.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_notification_star),
                                        contentDescription = null,
                                        tint = BrandEmerald,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                            }

                            Spacer(Modifier.height(26.dp))

                            Text(
                                text = stringResource(R.string.auth_signin_or_signup),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 31.sp,
                                    lineHeight = 38.sp,
                                ),
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onBackground,
                            )

                            Spacer(Modifier.height(12.dp))

                            Text(
                                text = actionReason.ifBlank { stringResource(R.string.auth_subtitle_modern) },
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )

                            Spacer(Modifier.height(34.dp))

                            // 1. Native Google Account Picker (shown ONLY when Google Sign-In is configured & working)
                            if (authGateway.isGoogleSignInConfigured) {
                                PerplexityAuthPillButton(
                                    label = stringResource(R.string.auth_continue_google),
                                    enabled = !isWorking,
                                    leadingContent = { GoogleGMark(modifier = Modifier.size(20.dp)) },
                                    onClick = { launchNativeGoogleSignIn() },
                                )
                                Spacer(Modifier.height(12.dp))
                            }

                            // 2. Email OTP (always available — Perplexity "Sign in with Email")
                            PerplexityAuthPillButton(
                                label = stringResource(R.string.auth_signin_email),
                                enabled = !isWorking,
                                leadingContent = {
                                    Icon(
                                        imageVector = Icons.Outlined.MailOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                                onClick = {
                                    errorMessage = null
                                    step = AuthFlowStep.ENTER_EMAIL
                                },
                            )

                            if (isWorking) {
                                Spacer(Modifier.height(16.dp))
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = BrandEmerald,
                                )
                            }

                            if (errorMessage != null) {
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            if (linkedAccounts.isNotEmpty()) {
                                Spacer(Modifier.height(26.dp))
                                Text(
                                    text = stringResource(R.string.auth_switch_account),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(8.dp))
                                linkedAccounts.forEach { acct ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onSwitchAccount(acct) },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = stringResource(R.string.auth_verified_cd),
                                                tint = BrandEmerald,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(acct.displayName, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "${acct.handle} · ${acct.provider.localizedDisplayName()}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Text(
                                                stringResource(R.string.auth_use_account),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = BrandEmerald,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Subtle Perplexity-style bottom policy footer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_privacy_policy),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    textDecoration = TextDecoration.Underline,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { legalDialogTab = 1 }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                            Text(
                                text = stringResource(R.string.settings_terms),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    textDecoration = TextDecoration.Underline,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { legalDialogTab = 0 }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }

                    AuthFlowStep.ENTER_EMAIL -> {
                        // Top bar: Back circle + Cancel
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(40.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        errorMessage = null
                                        step = AuthFlowStep.LANDING
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = stringResource(R.string.action_back),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = stringResource(R.string.action_cancel),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.auth_continue_email_title),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Normal,
                                ),
                                textAlign = TextAlign.Center,
                            )

                            Spacer(Modifier.height(24.dp))

                            OutlinedTextField(
                                value = emailInput,
                                onValueChange = {
                                    emailInput = it
                                    errorMessage = null
                                },
                                label = { Text(stringResource(R.string.auth_email_field)) },
                                placeholder = { Text("name@gmail.com") },
                                singleLine = true,
                                isError = errorMessage != null,
                                supportingText = errorMessage?.let { msg -> { Text(msg) } },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { sendEmailOtp() }),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BrandEmerald,
                                    focusedLabelColor = BrandEmerald,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Button(
                            onClick = { sendEmailOtp() },
                            enabled = !isWorking && emailInput.isNotBlank(),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onBackground,
                                contentColor = MaterialTheme.colorScheme.background,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                        ) {
                            if (isWorking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.background,
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.auth_continue_btn),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                    }

                    AuthFlowStep.VERIFY_CODE -> {
                        val challenge = activeChallenge
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(40.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        errorMessage = null
                                        step = AuthFlowStep.ENTER_EMAIL
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = stringResource(R.string.action_back),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = stringResource(R.string.action_cancel),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier.size(60.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.MailOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }

                            Spacer(Modifier.height(22.dp))

                            Text(
                                text = stringResource(R.string.auth_check_email_title),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Normal,
                                ),
                                textAlign = TextAlign.Center,
                            )

                            Spacer(Modifier.height(10.dp))

                            Text(
                                text = stringResource(
                                    R.string.auth_check_email_body,
                                    challenge?.normalizedIdentifier ?: emailInput.trim(),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )

                            if (challenge?.sandboxTestCode != null) {
                                Spacer(Modifier.height(12.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = BrandEmerald.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = "Test code: ${challenge.sandboxTestCode}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BrandEmerald,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }

                            Spacer(Modifier.height(24.dp))

                            Text(
                                text = stringResource(R.string.auth_enter_code_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Spacer(Modifier.height(10.dp))

                            // Perplexity-style centered verification code box (supports 6 to 10-digit OTPs)
                            Box(
                                modifier = Modifier
                                    .width(248.dp)
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                    .border(
                                        width = 1.5.dp,
                                        color = if (errorMessage != null) MaterialTheme.colorScheme.error else BrandEmerald.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(14.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                BasicTextField(
                                    value = codeInput,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(10)
                                        codeInput = digits
                                        errorMessage = null
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.NumberPassword,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { verifyEmailCode() }),
                                    textStyle = TextStyle(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 3.sp,
                                        textAlign = TextAlign.Center,
                                    ),
                                    cursorBrush = SolidColor(BrandEmerald),
                                    decorationBox = { inner ->
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            if (codeInput.isEmpty()) {
                                                Text(
                                                    text = "••••••",
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                                    fontSize = 18.sp,
                                                    letterSpacing = 4.sp,
                                                )
                                            }
                                            inner()
                                        }
                                    },
                                )
                            }

                            if (errorMessage != null) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            Spacer(Modifier.height(14.dp))

                            if (resendSecondsLeft > 0) {
                                Text(
                                    text = stringResource(R.string.auth_resend_in, resendSecondsLeft),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                TextButton(onClick = { sendEmailOtp() }, enabled = !isWorking) {
                                    Text(
                                        text = stringResource(R.string.auth_resend_code),
                                        color = BrandEmerald,
                                    )
                                }
                            }
                        }

                        // Perplexity-style side-by-side bottom pills: "Open Email App" | "Continue"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val emailIntent = Intent(Intent.ACTION_MAIN).apply {
                                        addCategory(Intent.CATEGORY_APP_EMAIL)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    val launched = runCatching {
                                        context.startActivity(emailIntent)
                                        true
                                    }.getOrDefault(false)
                                    if (!launched) {
                                        errorMessage = context.getString(R.string.auth_no_email_app)
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.auth_open_email_app),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                )
                            }

                            Button(
                                onClick = { verifyEmailCode() },
                                enabled = !isWorking && codeInput.length in 6..10,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.onBackground,
                                    contentColor = MaterialTheme.colorScheme.background,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                            ) {
                                if (isWorking) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.background,
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.auth_continue_btn),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    legalDialogTab?.let { tab ->
        AlertDialog(
            onDismissRequest = { legalDialogTab = null },
            title = {
                Text(
                    text = stringResource(
                        if (tab == 0) R.string.settings_terms_title else R.string.settings_privacy_policy_title,
                    ),
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = stringResource(
                            if (tab == 0) R.string.settings_terms_body else R.string.settings_privacy_policy_body,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { legalDialogTab = null }) {
                    Text(stringResource(R.string.action_done))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    "https://safeman-nassiry.github.io/starnook/privacy.html".toUri(),
                                ),
                            )
                        }
                    },
                ) {
                    Text(stringResource(R.string.settings_open_website))
                }
            },
        )
    }
}

@Composable
private fun PerplexityAuthPillButton(
    label: String,
    enabled: Boolean,
    leadingContent: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leadingContent()
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * Clean 4-color Google "G" emblem drawn in Compose Canvas (zero external drawable bloat).
 */
@Composable
private fun GoogleGMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.2f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 60f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.5f),
            end = Offset(size.width * 0.94f, size.height * 0.5f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt,
        )
    }
}
