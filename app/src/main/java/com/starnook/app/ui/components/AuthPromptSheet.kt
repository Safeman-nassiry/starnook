package com.starnook.app.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LockPerson
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.starnook.app.R
import com.starnook.app.data.auth.AuthGateway
import com.starnook.app.data.auth.OtpChallenge
import com.starnook.app.data.auth.OtpChallengeResult
import com.starnook.app.data.auth.OtpVerificationResult
import com.starnook.app.data.auth.SandboxAuthVerificationManager
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import com.starnook.app.data.seed.SeedDataLoader
import com.starnook.app.domain.model.AuthProvider
import com.starnook.app.domain.model.LinkedAccount
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.ui.i18n.localizedDisplayName
import com.starnook.app.ui.i18n.localizedPluralName
import com.starnook.app.ui.theme.BrandEmerald
import kotlinx.coroutines.delay
import java.io.File

private enum class AuthStep {
    CHOOSE_PROVIDER,
    ENTER_CONTACT,
    VERIFY_OTP,
    SETUP_PROFILE,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AuthPromptSheet(
    actionReason: String,
    linkedAccounts: List<LinkedAccount>,
    defaultHomeCity: String,
    authGateway: AuthGateway,
    onDecodeAvatarPreview: suspend (Uri) -> Bitmap?,
    onCropAndSaveAvatar: suspend (Uri, Float, Float, Float, Float) -> String?,
    onSwitchAccount: (LinkedAccount) -> Unit,
    onDismiss: () -> Unit,
    onCompleteVerifiedSignIn: (
        provider: AuthProvider,
        displayName: String,
        handle: String,
        identifier: String,
        avatarPath: String?,
        homeCity: String,
        preferredCategories: Set<PlaceCategory>,
        verifiedAtEpochMs: Long,
        isBackendVerified: Boolean,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var step by remember { mutableStateOf(AuthStep.CHOOSE_PROVIDER) }
    var selectedProvider by remember { mutableStateOf<AuthProvider?>(null) }
    var selectedCountryCode by remember { mutableStateOf("+212") }
    var identifierInput by remember { mutableStateOf("") }
    var activeChallenge by remember { mutableStateOf<OtpChallenge?>(null) }
    var otpInput by remember { mutableStateOf("") }
    var resendSecondsLeft by remember { mutableIntStateOf(0) }
    var verifiedIdentifier by remember { mutableStateOf("") }
    var verifiedAtEpochMs by remember { mutableLongStateOf(0L) }
    var isBackendVerified by remember { mutableStateOf(false) }
    var isAuthBusy by remember { mutableStateOf(false) }

    // Step 4: Pinterest-style account profile setup after verification
    var accountNameInput by remember { mutableStateOf("") }
    var usernameInput by remember { mutableStateOf("") }
    var avatarPath by remember { mutableStateOf<String?>(null) }
    var homeCity by remember { mutableStateOf(defaultHomeCity.ifBlank { "Rabat" }) }
    var preferredCategories by remember {
        mutableStateOf(setOf(PlaceCategory.CAFE, PlaceCategory.RESTAURANT))
    }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }

    LaunchedEffect(step, resendSecondsLeft) {
        if (step == AuthStep.VERIFY_OTP && resendSecondsLeft > 0) {
            delay(1_000L)
            resendSecondsLeft -= 1
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (step) {
                AuthStep.CHOOSE_PROVIDER -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LockPerson,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(9.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.auth_welcome_title),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = actionReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (linkedAccounts.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.auth_switch_account),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        linkedAccounts.forEach { acct ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSwitchAccount(acct) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = stringResource(R.string.auth_verified_cd),
                                        tint = BrandEmerald,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(acct.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${acct.handle} · ${acct.provider.localizedDisplayName()} (${acct.identifier})",
                                            style = MaterialTheme.typography.bodySmall,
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

                    Text(
                        text = stringResource(R.string.auth_connect_intro),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    AuthProviderButton(
                        icon = Icons.Outlined.VerifiedUser,
                        label = stringResource(R.string.auth_continue_google),
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = {
                            selectedProvider = AuthProvider.GOOGLE
                            identifierInput = ""
                            errorMessage = null
                            step = AuthStep.ENTER_CONTACT
                        },
                    )
                    AuthProviderButton(
                        icon = Icons.Outlined.MailOutline,
                        label = stringResource(R.string.auth_continue_gmail),
                        accentColor = Color(0xFFEA4335),
                        onClick = {
                            selectedProvider = AuthProvider.GMAIL
                            identifierInput = ""
                            errorMessage = null
                            step = AuthStep.ENTER_CONTACT
                        },
                    )
                    AuthProviderButton(
                        icon = Icons.Outlined.Groups,
                        label = stringResource(R.string.auth_continue_facebook),
                        accentColor = Color(0xFF1877F2),
                        onClick = {
                            selectedProvider = AuthProvider.FACEBOOK
                            identifierInput = ""
                            errorMessage = null
                            step = AuthStep.ENTER_CONTACT
                        },
                    )
                    AuthProviderButton(
                        icon = Icons.Outlined.PhoneAndroid,
                        label = stringResource(R.string.auth_continue_phone),
                        accentColor = BrandEmerald,
                        onClick = {
                            selectedProvider = AuthProvider.PHONE
                            identifierInput = ""
                            errorMessage = null
                            step = AuthStep.ENTER_CONTACT
                        },
                    )
                }

                AuthStep.ENTER_CONTACT -> {
                    val provider = selectedProvider ?: AuthProvider.PHONE
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            step = AuthStep.CHOOSE_PROVIDER
                            errorMessage = null
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.auth_verify_with, provider.localizedDisplayName()),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = stringResource(R.string.auth_step_1),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (provider == AuthProvider.PHONE) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("+212" to "🇲🇦 +212", "+33" to "🇫🇷 +33", "+1" to "🇺🇸 +1", "+34" to "🇪🇸 +34", "+44" to "🇬🇧 +44").forEach { (code, label) ->
                                FilterChip(
                                    selected = selectedCountryCode == code,
                                    onClick = { selectedCountryCode = code },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }

                    val idLabel = when (provider) {
                        AuthProvider.PHONE -> stringResource(R.string.auth_phone_label, selectedCountryCode)
                        AuthProvider.GMAIL -> stringResource(R.string.auth_gmail_label)
                        AuthProvider.GOOGLE -> stringResource(R.string.auth_google_label)
                        AuthProvider.FACEBOOK -> stringResource(R.string.auth_facebook_label)
                        AuthProvider.GUEST -> stringResource(R.string.auth_account_label)
                    }
                    val idPlaceholder = when (provider) {
                        AuthProvider.PHONE -> "6XX XXX XXX"
                        AuthProvider.GMAIL -> "name@gmail.com"
                        AuthProvider.GOOGLE -> "name@gmail.com"
                        AuthProvider.FACEBOOK -> "name@email.com or @username"
                        AuthProvider.GUEST -> ""
                    }

                    OutlinedTextField(
                        value = identifierInput,
                        onValueChange = {
                            identifierInput = it
                            errorMessage = null
                        },
                        label = { Text(idLabel) },
                        placeholder = { Text(idPlaceholder) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (provider == AuthProvider.PHONE) {
                                    Icons.Outlined.PhoneAndroid
                                } else {
                                    Icons.Outlined.AlternateEmail
                                },
                                contentDescription = null,
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (provider == AuthProvider.PHONE) {
                                KeyboardType.Phone
                            } else {
                                KeyboardType.Email
                            },
                        ),
                        singleLine = true,
                        isError = errorMessage != null,
                        supportingText = errorMessage?.let { msg -> { Text(msg) } },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Button(
                        enabled = !isAuthBusy,
                        onClick = {
                            val raw = if (provider == AuthProvider.PHONE && !identifierInput.trim().startsWith("+")) {
                                "$selectedCountryCode${identifierInput.trim().trimStart('0')}"
                            } else {
                                identifierInput.trim()
                            }
                            val validation = authGateway.validateIdentifier(provider, raw)
                            validation.onSuccess { normalized ->
                                isAuthBusy = true
                                errorMessage = null
                                scope.launch {
                                    when (val res = authGateway.requestVerificationChallenge(provider, normalized)) {
                                        is OtpChallengeResult.Sent -> {
                                            activeChallenge = res.challenge
                                            otpInput = ""
                                            resendSecondsLeft = SandboxAuthVerificationManager.RESEND_COOLDOWN_SECONDS
                                            step = AuthStep.VERIFY_OTP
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
                                    isAuthBusy = false
                                }
                            }.onFailure { err ->
                                errorMessage = err.message ?: context.getString(R.string.auth_invalid_contact)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(
                            if (isAuthBusy) stringResource(R.string.auth_sending) else stringResource(R.string.auth_send_code),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    if (!authGateway.isLiveBackendConnected && !authGateway.isSandboxEnabled) {
                        OutlinedButton(
                            onClick = {
                                verifiedIdentifier = ""
                                verifiedAtEpochMs = System.currentTimeMillis()
                                isBackendVerified = false
                                errorMessage = null
                                step = AuthStep.SETUP_PROFILE
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(stringResource(R.string.auth_continue_offline))
                        }
                    }
                }

                AuthStep.VERIFY_OTP -> {
                    val challenge = activeChallenge
                    val provider = selectedProvider ?: AuthProvider.PHONE
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            step = AuthStep.ENTER_CONTACT
                            errorMessage = null
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.auth_enter_code_title),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = stringResource(R.string.auth_step_2, challenge?.maskedTarget ?: ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (challenge != null && !authGateway.isLiveBackendConnected && challenge.sandboxTestCode != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MarkEmailRead,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.auth_sandbox_title),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = stringResource(R.string.auth_sandbox_code, challenge.sandboxTestCode),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = otpInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(SandboxAuthVerificationManager.OTP_LENGTH)
                            otpInput = digits
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.auth_code_label)) },
                        placeholder = { Text("••••••") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        isError = errorMessage != null,
                        supportingText = errorMessage?.let { msg -> { Text(msg) } },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (resendSecondsLeft > 0) {
                                stringResource(R.string.auth_resend_in, resendSecondsLeft)
                            } else {
                                stringResource(R.string.auth_didnt_receive)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            enabled = resendSecondsLeft == 0 && challenge != null && !isAuthBusy,
                            onClick = {
                                if (challenge != null) {
                                    isAuthBusy = true
                                    scope.launch {
                                        when (val res = authGateway.requestVerificationChallenge(provider, challenge.normalizedIdentifier)) {
                                            is OtpChallengeResult.Sent -> {
                                                activeChallenge = res.challenge
                                                resendSecondsLeft = SandboxAuthVerificationManager.RESEND_COOLDOWN_SECONDS
                                                otpInput = ""
                                                errorMessage = null
                                            }
                                            is OtpChallengeResult.RateLimited -> {
                                                errorMessage = context.getString(R.string.auth_wait_resend, res.retryAfterSeconds)
                                            }
                                            is OtpChallengeResult.BackendUnavailable -> errorMessage = res.message
                                            is OtpChallengeResult.Error -> errorMessage = res.message
                                        }
                                        isAuthBusy = false
                                    }
                                }
                            },
                        ) {
                            Text(stringResource(R.string.auth_resend_code))
                        }
                    }

                    Button(
                        onClick = {
                            if (challenge == null) {
                                errorMessage = context.getString(R.string.auth_session_expired)
                                return@Button
                            }
                            isAuthBusy = true
                            scope.launch {
                                when (val result = authGateway.verifyCode(challenge.challengeId, otpInput)) {
                                    is OtpVerificationResult.Verified -> {
                                        verifiedIdentifier = result.normalizedIdentifier
                                        verifiedAtEpochMs = result.verifiedAtEpochMs
                                        isBackendVerified = result.isBackendVerified
                                        val baseSuggestion = result.normalizedIdentifier
                                            .substringBefore("@")
                                            .removePrefix("@")
                                            .replace(Regex("[^A-Za-z0-9]"), "")
                                        if (accountNameInput.isBlank() && baseSuggestion.isNotBlank() && provider != AuthProvider.PHONE) {
                                            accountNameInput = baseSuggestion.replaceFirstChar { it.uppercase() }
                                        }
                                        if (usernameInput.isBlank() && baseSuggestion.isNotBlank() && provider != AuthProvider.PHONE) {
                                            usernameInput = baseSuggestion.lowercase()
                                        }
                                        errorMessage = null
                                        step = AuthStep.SETUP_PROFILE
                                    }
                                    is OtpVerificationResult.InvalidCode -> {
                                        errorMessage = context.resources.getQuantityString(
                                            R.plurals.auth_invalid_code_attempts,
                                            result.attemptsRemaining,
                                            result.attemptsRemaining,
                                        )
                                    }
                                    OtpVerificationResult.Expired -> {
                                        errorMessage = context.getString(R.string.auth_code_expired)
                                    }
                                    OtpVerificationResult.TooManyAttempts -> {
                                        errorMessage = context.getString(R.string.auth_too_many_attempts)
                                    }
                                    is OtpVerificationResult.RateLimited -> {
                                        errorMessage = context.getString(R.string.auth_rate_limited_wait, result.retryAfterSeconds)
                                    }
                                    is OtpVerificationResult.Error -> {
                                        errorMessage = result.message
                                    }
                                }
                                isAuthBusy = false
                            }
                        },
                        enabled = !isAuthBusy && otpInput.length == SandboxAuthVerificationManager.OTP_LENGTH,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(stringResource(R.string.auth_verify_continue), fontWeight = FontWeight.SemiBold)
                    }
                }

                AuthStep.SETUP_PROFILE -> {
                    val provider = selectedProvider ?: AuthProvider.PHONE
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = BrandEmerald.copy(alpha = 0.16f),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = stringResource(R.string.auth_verified_cd),
                                    tint = BrandEmerald,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(stringResource(R.string.auth_setup_title), style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = stringResource(R.string.auth_step_3, provider.localizedDisplayName(), verifiedIdentifier),
                                style = MaterialTheme.typography.labelSmall,
                                color = BrandEmerald,
                            )
                        }
                    }

                    // Avatar Picker (Pinterest-style)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .border(2.dp, BrandEmerald, CircleShape)
                                .clickable {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!avatarPath.isNullOrBlank() && File(avatarPath!!).exists()) {
                                AsyncImage(
                                    model = File(avatarPath!!),
                                    contentDescription = stringResource(R.string.auth_selected_avatar_cd),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(30.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        OutlinedButton(
                            onClick = {
                                avatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        ) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (avatarPath == null) stringResource(R.string.auth_choose_photo) else stringResource(R.string.auth_change_photo))
                        }
                    }

                    OutlinedTextField(
                        value = accountNameInput,
                        onValueChange = {
                            accountNameInput = it
                            if (usernameInput.isBlank()) {
                                usernameInput = it.lowercase().replace(Regex("[^a-z0-9._]"), "")
                            }
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.auth_account_name_label)) },
                        placeholder = { Text(stringResource(R.string.auth_account_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = {
                            usernameInput = it.lowercase().replace(Regex("[^a-z0-9._]"), "")
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.auth_username_label)) },
                        prefix = { Text("@") },
                        placeholder = { Text(stringResource(R.string.auth_username_hint)) },
                        singleLine = true,
                        isError = errorMessage != null,
                        supportingText = errorMessage?.let { msg -> { Text(msg) } },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text(stringResource(R.string.onboarding_home_city), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SeedDataLoader.moroccoCities.forEach { city ->
                            FilterChip(
                                selected = homeCity == city.name,
                                onClick = { homeCity = city.name },
                                label = { Text(city.name) },
                            )
                        }
                    }

                    Text(stringResource(R.string.auth_love_discovering), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlaceCategory.entries.forEach { cat ->
                            val selected = cat in preferredCategories
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    preferredCategories = if (selected && preferredCategories.size > 1) {
                                        preferredCategories - cat
                                    } else {
                                        preferredCategories + cat
                                    }
                                },
                                label = { Text(cat.localizedPluralName()) },
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val cleanName = accountNameInput.trim()
                            val cleanHandle = usernameInput.trim().removePrefix("@")
                            if (cleanName.length < 2) {
                                errorMessage = context.getString(R.string.auth_name_min_err)
                                return@Button
                            }
                            if (cleanHandle.length < 3) {
                                errorMessage = context.getString(R.string.auth_username_min_err)
                                return@Button
                            }
                            onCompleteVerifiedSignIn(
                                provider,
                                cleanName,
                                "@$cleanHandle",
                                verifiedIdentifier,
                                avatarPath,
                                homeCity,
                                preferredCategories,
                                verifiedAtEpochMs,
                                isBackendVerified,
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(stringResource(R.string.auth_create_account), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    pendingCropUri?.let { uri ->
        AvatarCropDialog(
            imageUri = uri,
            onDecodeBitmap = onDecodeAvatarPreview,
            onCropAndSave = onCropAndSaveAvatar,
            onResult = { cropped ->
                pendingCropUri = null
                if (!cropped.isNullOrBlank()) {
                    avatarPath = cropped
                }
            },
            onDismiss = { pendingCropUri = null },
        )
    }
}

@Composable
private fun AuthProviderButton(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
