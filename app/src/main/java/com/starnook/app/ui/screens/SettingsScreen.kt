package com.starnook.app.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.starnook.app.BuildConfig
import com.starnook.app.R
import com.starnook.app.data.seed.SeedDataLoader
import com.starnook.app.domain.model.AppLanguage
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.notifications.StarNookNotificationManager
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.ConfirmDestructiveDialog
import com.starnook.app.ui.i18n.localizedDisplayName
import com.starnook.app.ui.i18n.localizedPluralName
import com.starnook.app.ui.theme.BrandEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

private enum class SettingsSubPage(val titleRes: Int) {
    MAIN(R.string.settings_title),
    LANGUAGE(R.string.settings_language),
    THEME(R.string.settings_theme),
    FEED_TUNER(R.string.settings_feed_preferences),
    NOTIFICATIONS(R.string.settings_notifications),
    PRIVACY_AND_DATA(R.string.settings_privacy_data),
    REPORTS_CENTER(R.string.settings_reports_center),
    LABS(R.string.settings_labs),
    SECURITY(R.string.settings_security),
    HELP_CENTER(R.string.settings_help_center),
    TERMS_OF_SERVICE(R.string.settings_terms),
    PRIVACY_POLICY(R.string.settings_privacy_policy),
    ABOUT(R.string.settings_about),
}

/**
 * Instagram-style hierarchical Settings & Activity screen:
 * Clean main rows (Icon + Title + Current Value + >) that push into dedicated sub-pages
 * for Language, Dark mode, Feed preferences, Notifications, Privacy & data, Security, and Support.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: StarNookUiState,
    notificationManager: StarNookNotificationManager,
    onBack: () -> Unit,
    onOpenSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAppLanguage: (AppLanguage) -> Unit,
    onUpdateSettingsPreferences: (
        isPrivateAccount: Boolean?,
        showTasteScoreOnProfile: Boolean?,
        notifyNearbySpots: Boolean?,
        notifyReactionsAndComments: Boolean?,
        notifyWeeklyRecap: Boolean?,
        homeCity: String?,
        preferredCategories: Set<PlaceCategory>?,
    ) -> Unit,
    onSetTwoFactorEnabled: (Boolean) -> Unit,
    onUpdateLabsSettings: (smartTasteInsights: Boolean?, mapHeatmapPreview: Boolean?, sparkleEffects: Boolean?) -> Unit,
    onSubmitViolationReport: (targetName: String, reason: String, details: String, onDone: () -> Unit) -> Unit,
    onClearImageCache: (onDone: () -> Unit) -> Unit,
    onExportBackupJson: suspend () -> String,
    onImportBackupJson: (rawJson: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onDeleteAllData: (onComplete: () -> Unit) -> Unit,
    onUnblockHandle: (String) -> Unit = {},
    onRestoreHiddenPlaces: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val prefs = state.preferences

    var activeSubPage by remember { mutableStateOf(SettingsSubPage.MAIN) }
    var searchQuery by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var notifPermissionGranted by remember { mutableStateOf(notificationManager.hasNotificationPermission()) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifPermissionGranted = granted || notificationManager.hasNotificationPermission()
    }

    BackHandler(enabled = activeSubPage != SettingsSubPage.MAIN) {
        activeSubPage = SettingsSubPage.MAIN
    }

    val restoreOkText = stringResource(R.string.settings_restore_ok)
    val restoreErrText = stringResource(R.string.settings_restore_err)
    val importPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (raw.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(restoreErrText)
                } else {
                    onImportBackupJson(raw) { result ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (result.isSuccess) restoreOkText else restoreErrText,
                            )
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        if (activeSubPage == SettingsSubPage.MAIN) {
                            onBack()
                        } else {
                            activeSubPage = SettingsSubPage.MAIN
                        }
                    },
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(stringResource(activeSubPage.titleRes), style = MaterialTheme.typography.titleLarge)
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                when (activeSubPage) {
                    SettingsSubPage.MAIN -> {
                        val currentThemeLabel = when (prefs.themeMode) {
                            ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                            ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                            ThemeMode.DARK -> stringResource(R.string.theme_dark)
                        }
                        val currentLanguageLabel = if (prefs.appLanguage == AppLanguage.SYSTEM) {
                            stringResource(R.string.theme_system)
                        } else {
                            prefs.appLanguage.nativeLabel
                        }

                        // Settings Search Bar with instant Clear
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(stringResource(R.string.settings_search_hint)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Clear,
                                            contentDescription = stringResource(R.string.action_cancel),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        val q = searchQuery.trim().lowercase()
                        fun matches(vararg terms: String): Boolean =
                            q.isEmpty() || terms.any { it.lowercase().contains(q) }

                        val showAccount = matches(prefs.displayName, prefs.handle, "account", "sign in", "حساب", "دخول", "compte", "connexion")
                        val showHowYouUse = matches("notifications", "feed", "city", "إشعارات", "محتوى", "مدينة", "notifications", "fil", "ville")
                        val showAppMedia = matches("language", "dark mode", "theme", "appearance", "لغة", "الوضع", "داكن", "مظهر", "langue", "sombre", "thème")
                        val showPreferences = matches("privacy", "data", "cloud", "sync", "labs", "خصوصية", "بيانات", "مختبر", "مزامنة", "confidentialité", "données")
                        val showLogin = matches("login", "add account", "security", "log out", "sign out", "أمان", "حساب", "خروج", "sécurité", "déconnexion")
                        val showSupport = matches("report", "help", "terms", "privacy policy", "about", "بلاغ", "مساعدة", "شروط", "حول", "سياسة", "aide", "propos")

                        if (!showAccount && !showHowYouUse && !showAppMedia && !showPreferences && !showLogin && !showSupport) {
                            SettingsGroupCard {
                                Text(
                                    text = stringResource(R.string.settings_no_matches),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }

                        // Your account
                        if (showAccount) {
                            SettingsSectionHeader(stringResource(R.string.settings_section_account))
                            SettingsGroupCard {
                                if (prefs.isSignedIn) {
                                    SettingsActionRow(
                                        icon = Icons.Outlined.AccountCircle,
                                        title = prefs.displayName,
                                        subtitle = "${prefs.handle} · ${prefs.authProvider.localizedDisplayName()}",
                                        verifiedBadge = if (prefs.isVerified) stringResource(R.string.auth_verified_cd) else null,
                                        showChevron = false,
                                        onClick = onOpenSignIn,
                                    )
                                } else {
                                    SettingsActionRow(
                                        icon = Icons.AutoMirrored.Outlined.Login,
                                        title = stringResource(R.string.settings_sign_in_title),
                                        subtitle = stringResource(R.string.settings_sign_in_sub),
                                        onClick = onOpenSignIn,
                                    )
                                }
                            }
                        }

                        // How you use starnook
                        if (showHowYouUse) {
                            SettingsSectionHeader(stringResource(R.string.settings_section_how_you_use))
                            SettingsGroupCard {
                                SettingsActionRow(
                                    icon = Icons.Outlined.NotificationsNone,
                                    title = stringResource(R.string.settings_notifications),
                                    subtitle = stringResource(R.string.settings_notif_sub),
                                    onClick = { activeSubPage = SettingsSubPage.NOTIFICATIONS },
                                )
                                SettingsDivider()
                                SettingsActionRow(
                                    icon = Icons.Outlined.Tune,
                                    title = stringResource(R.string.settings_feed_preferences),
                                    subtitle = pluralStringResource(
                                        R.plurals.settings_feed_sub,
                                        prefs.preferredCategories.size,
                                        prefs.homeCity,
                                        prefs.preferredCategories.size,
                                    ),
                                    valueText = prefs.homeCity,
                                    onClick = { activeSubPage = SettingsSubPage.FEED_TUNER },
                                )
                            }
                        }

                        // Your app and media (Language & Dark mode push to dedicated sub-pages)
                        if (showAppMedia) {
                            SettingsSectionHeader(stringResource(R.string.settings_section_app_media))
                            SettingsGroupCard {
                                SettingsActionRow(
                                    icon = Icons.Outlined.Language,
                                    title = stringResource(R.string.settings_language),
                                    subtitle = stringResource(R.string.settings_language_desc),
                                    valueText = currentLanguageLabel,
                                    onClick = { activeSubPage = SettingsSubPage.LANGUAGE },
                                )
                                SettingsDivider()
                                SettingsActionRow(
                                    icon = Icons.Outlined.DarkMode,
                                    title = stringResource(R.string.settings_theme),
                                    subtitle = stringResource(R.string.settings_theme_desc),
                                    valueText = currentThemeLabel,
                                    onClick = { activeSubPage = SettingsSubPage.THEME },
                                )
                            }
                        }

                        // Preferences & Early Access
                        if (showPreferences) {
                            SettingsSectionHeader(stringResource(R.string.settings_preferences))
                            SettingsGroupCard {
                                SettingsActionRow(
                                    icon = Icons.Outlined.PrivacyTip,
                                    title = stringResource(R.string.settings_privacy_data),
                                    subtitle = stringResource(R.string.settings_privacy_sub),
                                    onClick = { activeSubPage = SettingsSubPage.PRIVACY_AND_DATA },
                                )
                                SettingsDivider()
                                SettingsActionRow(
                                    icon = Icons.Outlined.Science,
                                    title = stringResource(R.string.settings_labs_short),
                                    subtitle = stringResource(R.string.settings_labs_sub),
                                    onClick = { activeSubPage = SettingsSubPage.LABS },
                                )
                            }
                        }

                        // Login
                        val logoutDoneText = stringResource(R.string.settings_logout_done)
                        val logoutAlreadyText = stringResource(R.string.settings_logout_already)
                        if (showLogin) {
                            SettingsSectionHeader(stringResource(R.string.settings_login))
                            SettingsGroupCard {
                                SettingsActionRow(
                                    icon = Icons.Outlined.PersonAdd,
                                    title = stringResource(R.string.settings_add_account),
                                    subtitle = if (prefs.linkedAccounts.isEmpty()) {
                                        stringResource(R.string.settings_add_account_empty)
                                    } else {
                                        pluralStringResource(R.plurals.settings_add_account_count, prefs.linkedAccounts.size, prefs.linkedAccounts.size)
                                    },
                                    onClick = onOpenSignIn,
                                )
                                SettingsDivider()
                                SettingsActionRow(
                                    icon = Icons.Outlined.Security,
                                    title = stringResource(R.string.settings_security),
                                    subtitle = if (prefs.twoFactorEnabled) {
                                        stringResource(R.string.settings_security_2fa_on)
                                    } else {
                                        stringResource(R.string.settings_security_2fa_off)
                                    },
                                    onClick = { activeSubPage = SettingsSubPage.SECURITY },
                                )
                                SettingsDivider()
                                SettingsActionRow(
                                    icon = Icons.AutoMirrored.Outlined.Logout,
                                    title = stringResource(R.string.settings_log_out),
                                    subtitle = if (prefs.isSignedIn) {
                                        stringResource(R.string.settings_logout_signed, prefs.handle)
                                    } else {
                                        stringResource(R.string.settings_logout_guest)
                                    },
                                    isDestructive = prefs.isSignedIn,
                                    showChevron = false,
                                    onClick = {
                                        if (prefs.isSignedIn) {
                                            onSignOut()
                                            scope.launch { snackbarHostState.showSnackbar(logoutDoneText) }
                                        } else {
                                            scope.launch { snackbarHostState.showSnackbar(logoutAlreadyText) }
                                        }
                                    },
                                )
                            }
                        }

                        // More info and support
                        if (showSupport) {
                            SettingsSectionHeader(stringResource(R.string.settings_support))
                            SettingsGroupCard {
                                SettingsActionRow(
                                    icon = Icons.Outlined.Flag,
                                    title = stringResource(R.string.settings_reports_center),
                                    subtitle = stringResource(R.string.settings_reports_sub),
                                    onClick = { activeSubPage = SettingsSubPage.REPORTS_CENTER },
                                )
                                SettingsDivider()
                                SettingsActionRow(
                                    icon = Icons.AutoMirrored.Outlined.HelpOutline,
                                    title = stringResource(R.string.settings_help_center),
                                    subtitle = stringResource(R.string.settings_help_sub),
                                    onClick = { activeSubPage = SettingsSubPage.HELP_CENTER },
                                )
                                SettingsDivider()
                                SettingsActionRow(
                                    icon = Icons.Outlined.Description,
                                    title = stringResource(R.string.settings_terms),
                                    subtitle = stringResource(R.string.settings_terms_sub),
                                    onClick = { activeSubPage = SettingsSubPage.TERMS_OF_SERVICE },
                                )
                                SettingsDivider()
                                SettingsActionRow(
                                    icon = Icons.Outlined.Policy,
                                    title = stringResource(R.string.settings_privacy_policy),
                                    subtitle = stringResource(R.string.settings_privacy_policy_sub),
                                    onClick = { activeSubPage = SettingsSubPage.PRIVACY_POLICY },
                                )
                                SettingsDivider()
                                SettingsActionRow(
                                    icon = Icons.Outlined.Info,
                                    title = stringResource(R.string.settings_about),
                                    subtitle = stringResource(R.string.settings_about_sub, BuildConfig.VERSION_NAME),
                                    onClick = { activeSubPage = SettingsSubPage.ABOUT },
                                )
                            }
                        }
                    }

                    SettingsSubPage.LANGUAGE -> {
                        Text(
                            text = stringResource(R.string.settings_language_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        SettingsGroupCard {
                            AppLanguage.entries.forEachIndexed { idx, lang ->
                                if (idx > 0) SettingsDivider()
                                val title = if (lang == AppLanguage.SYSTEM) {
                                    stringResource(R.string.theme_system)
                                } else {
                                    lang.nativeLabel
                                }
                                val subtitle = when (lang) {
                                    AppLanguage.SYSTEM -> stringResource(R.string.language_system_desc)
                                    AppLanguage.ENGLISH -> "International"
                                    AppLanguage.ARABIC -> "Arabic · RTL"
                                    AppLanguage.FRENCH -> "French"
                                    AppLanguage.SPANISH -> "Spanish"
                                    AppLanguage.GERMAN -> "German"
                                    AppLanguage.PORTUGUESE -> "Portuguese"
                                    AppLanguage.ITALIAN -> "Italian"
                                    AppLanguage.TURKISH -> "Turkish"
                                }
                                SettingsRadioRow(
                                    title = title,
                                    subtitle = subtitle,
                                    selected = prefs.appLanguage == lang,
                                    onClick = { onSetAppLanguage(lang) },
                                )
                            }
                        }
                    }

                    SettingsSubPage.THEME -> {
                        Text(
                            text = stringResource(R.string.settings_theme_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        SettingsGroupCard {
                            val themeItems = listOf(
                                ThemeMode.DARK to Pair(
                                    stringResource(R.string.theme_dark),
                                    stringResource(R.string.theme_dark_desc),
                                ),
                                ThemeMode.LIGHT to Pair(
                                    stringResource(R.string.theme_light),
                                    stringResource(R.string.theme_light_desc),
                                ),
                                ThemeMode.SYSTEM to Pair(
                                    stringResource(R.string.theme_system),
                                    stringResource(R.string.theme_system_desc),
                                ),
                            )
                            themeItems.forEachIndexed { idx, (mode, labels) ->
                                if (idx > 0) SettingsDivider()
                                SettingsRadioRow(
                                    title = labels.first,
                                    subtitle = labels.second,
                                    selected = prefs.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                )
                            }
                        }
                    }

                    SettingsSubPage.FEED_TUNER -> {
                        var tunedCity by remember(prefs.homeCity) { mutableStateOf(prefs.homeCity) }
                        var tunedCats by remember(prefs.preferredCategories) { mutableStateOf(prefs.preferredCategories) }

                        SettingsSectionHeader(stringResource(R.string.city_label))
                        SettingsGroupCard {
                            FlowRow(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SeedDataLoader.moroccoCities.forEach { city ->
                                    FilterChip(
                                        selected = tunedCity.equals(city.name, ignoreCase = true),
                                        onClick = { tunedCity = city.name },
                                        label = { Text(city.name) },
                                    )
                                }
                            }
                        }

                        SettingsSectionHeader(stringResource(R.string.place_types_label))
                        SettingsGroupCard {
                            FlowRow(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PlaceCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = cat in tunedCats,
                                        onClick = {
                                            tunedCats = if (cat in tunedCats && tunedCats.size > 1) {
                                                tunedCats - cat
                                            } else {
                                                tunedCats + cat
                                            }
                                        },
                                        label = { Text(cat.localizedPluralName()) },
                                    )
                                }
                            }
                        }

                        val feedSavedText = stringResource(R.string.settings_feed_saved)
                        Button(
                            onClick = {
                                onUpdateSettingsPreferences(null, null, null, null, null, tunedCity, tunedCats)
                                activeSubPage = SettingsSubPage.MAIN
                                scope.launch { snackbarHostState.showSnackbar(feedSavedText) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(stringResource(R.string.action_save))
                        }
                    }

                    SettingsSubPage.NOTIFICATIONS -> {
                        val notifSentText = stringResource(R.string.notif_sent_feedback)
                        val notifBlockedText = stringResource(R.string.notif_blocked_feedback)
                        val sampleNearbyPlace = remember(state.places, prefs.homeCity) {
                            state.places.firstOrNull { it.city.equals(prefs.homeCity, ignoreCase = true) }
                                ?: state.places.firstOrNull()
                        }

                        SettingsGroupCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (notifPermissionGranted) Icons.Outlined.CheckCircle else Icons.Outlined.NotificationsNone,
                                    contentDescription = null,
                                    tint = if (notifPermissionGranted) BrandEmerald else MaterialTheme.colorScheme.error,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.notif_permission_title), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (notifPermissionGranted) {
                                            stringResource(R.string.notif_permission_granted)
                                        } else {
                                            stringResource(R.string.notif_permission_denied)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (!notifPermissionGranted) {
                                    Button(
                                        onClick = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                }
                                                runCatching { context.startActivity(intent) }
                                            }
                                        },
                                    ) {
                                        Text(stringResource(R.string.notif_allow_btn))
                                    }
                                }
                            }
                        }

                        SettingsGroupCard {
                            SettingsSwitchRow(
                                icon = Icons.Outlined.NotificationsNone,
                                title = stringResource(R.string.notif_channel_nearby_title),
                                subtitle = stringResource(R.string.notif_nearby_sub, prefs.homeCity),
                                checked = prefs.notifyNearbySpots,
                                onCheckedChange = { enabled ->
                                    onUpdateSettingsPreferences(null, null, enabled, null, null, null, null)
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifPermissionGranted) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                            )
                            SettingsDivider()
                            SettingsSwitchRow(
                                icon = Icons.Outlined.NotificationsNone,
                                title = stringResource(R.string.notif_channel_social_title),
                                subtitle = stringResource(R.string.notif_social_sub),
                                checked = prefs.notifyReactionsAndComments,
                                onCheckedChange = { enabled ->
                                    onUpdateSettingsPreferences(null, null, null, enabled, null, null, null)
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifPermissionGranted) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                            )
                            SettingsDivider()
                            SettingsSwitchRow(
                                icon = Icons.Outlined.NotificationsNone,
                                title = stringResource(R.string.notif_channel_weekly_title),
                                subtitle = stringResource(R.string.notif_weekly_sub),
                                checked = prefs.notifyWeeklyRecap,
                                onCheckedChange = { enabled ->
                                    onUpdateSettingsPreferences(null, null, null, null, enabled, null, null)
                                    notificationManager.syncWeeklyRecapSchedule(enabled)
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifPermissionGranted) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                            )
                        }

                        SettingsGroupCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val sent = notificationManager.sendNearbySpotNotification(
                                            placeName = sampleNearbyPlace?.name ?: "Café des Oudayas",
                                            areaLabel = sampleNearbyPlace?.city ?: prefs.homeCity,
                                            enabled = true,
                                        )
                                        notifPermissionGranted = notificationManager.hasNotificationPermission()
                                        scope.launch {
                                            snackbarHostState.showSnackbar(if (sent) notifSentText else notifBlockedText)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.notif_test_nearby))
                                }
                                OutlinedButton(
                                    onClick = {
                                        val sent = notificationManager.sendWeeklyRecapNotification(
                                            visitedCount = state.visits.size,
                                            savedCount = state.savedPlaceIds.size,
                                            homeCity = prefs.homeCity,
                                            enabled = true,
                                        )
                                        notifPermissionGranted = notificationManager.hasNotificationPermission()
                                        scope.launch {
                                            snackbarHostState.showSnackbar(if (sent) notifSentText else notifBlockedText)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.notif_test_weekly))
                                }
                            }
                        }
                    }

                    SettingsSubPage.PRIVACY_AND_DATA -> {
                        SettingsSectionHeader(stringResource(R.string.cloud_sync_section))
                        SettingsGroupCard {
                            val sync = state.cloudSyncSummary
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (sync.isCloudConnected) {
                                            stringResource(R.string.cloud_provider_supabase)
                                        } else {
                                            stringResource(R.string.cloud_provider_local)
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = if (sync.isCloudConnected) {
                                            stringResource(R.string.cloud_status_synced)
                                        } else {
                                            stringResource(R.string.cloud_status_local_first)
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (sync.isCloudConnected) BrandEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.cloud_sync_summary,
                                        sync.totalPendingItems,
                                        sync.totalPendingItems,
                                        sync.outboxPendingCount,
                                        sync.customPlacesCount,
                                        sync.visitsCount,
                                        sync.commentsCount,
                                        sync.interactionsCount,
                                        sync.followedHandlesCount,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                state.healthSnapshot?.let { health ->
                                    Text(
                                        text = pluralStringResource(
                                            R.plurals.cloud_telemetry_summary,
                                            health.totalSqlQueries.toInt().coerceAtMost(Int.MAX_VALUE),
                                            health.totalSqlQueries,
                                            health.slowSqlQueries,
                                            health.dailyOsmCalls,
                                            state.recentDiagnosticErrorsCount,
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        SettingsSectionHeader(stringResource(R.string.settings_privacy_visibility))
                        SettingsGroupCard {
                            SettingsSwitchRow(
                                icon = Icons.Outlined.Lock,
                                title = stringResource(R.string.settings_private_profile_title),
                                subtitle = stringResource(R.string.settings_private_profile_sub),
                                checked = prefs.isPrivateAccount,
                                onCheckedChange = {
                                    onUpdateSettingsPreferences(it, null, null, null, null, null, null)
                                },
                            )
                            SettingsDivider()
                            SettingsSwitchRow(
                                icon = Icons.Outlined.Visibility,
                                title = stringResource(R.string.settings_show_taste_title),
                                subtitle = stringResource(R.string.settings_show_taste_sub),
                                checked = prefs.showTasteScoreOnProfile,
                                onCheckedChange = {
                                    onUpdateSettingsPreferences(null, it, null, null, null, null, null)
                                },
                            )
                        }

                        SettingsSectionHeader(stringResource(R.string.ugc_blocked_section))
                        SettingsGroupCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.ugc_blocked_users_count,
                                        prefs.blockedHandles.size,
                                        prefs.blockedHandles.size,
                                        prefs.hiddenPlaceIds.size,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (prefs.blockedHandles.isEmpty() && prefs.hiddenPlaceIds.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.ugc_empty_safety),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    prefs.blockedHandles.forEach { blockedHandle ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = blockedHandle,
                                                style = MaterialTheme.typography.titleSmall,
                                            )
                                            TextButton(onClick = { onUnblockHandle(blockedHandle) }) {
                                                Text(stringResource(R.string.ugc_unblock))
                                            }
                                        }
                                    }
                                    if (prefs.hiddenPlaceIds.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = onRestoreHiddenPlaces,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(stringResource(R.string.ugc_restore_hidden))
                                        }
                                    }
                                }
                            }
                        }

                        SettingsSectionHeader(stringResource(R.string.settings_permissions_header))
                        SettingsGroupCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    stringResource(R.string.settings_permissions_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        val cacheClearedText = stringResource(R.string.settings_cache_cleared)
                        SettingsSectionHeader(stringResource(R.string.settings_data_controls))
                        SettingsGroupCard {
                            SettingsActionRow(
                                icon = Icons.Outlined.CleaningServices,
                                title = stringResource(R.string.settings_clear_cache_title),
                                subtitle = stringResource(R.string.settings_clear_cache_sub),
                                showChevron = false,
                                onClick = {
                                    onClearImageCache {
                                        scope.launch { snackbarHostState.showSnackbar(cacheClearedText) }
                                    }
                                },
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.Download,
                                title = stringResource(R.string.settings_export_title),
                                subtitle = stringResource(R.string.settings_export_sub),
                                showChevron = false,
                                onClick = {
                                    val chooserTitle = context.getString(R.string.settings_export_chooser)
                                    scope.launch {
                                        val json = onExportBackupJson()
                                        val fileUri = withContext(Dispatchers.IO) {
                                            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                                            val outFile = File(exportDir, "starnook-archive.json")
                                            outFile.writeText(json)
                                            FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                outFile,
                                            )
                                        }
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_STREAM, fileUri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, chooserTitle))
                                    }
                                },
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.Upload,
                                title = stringResource(R.string.settings_restore_title),
                                subtitle = stringResource(R.string.settings_restore_sub),
                                showChevron = false,
                                onClick = { importPicker.launch(arrayOf("application/json", "text/plain")) },
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.DeleteForever,
                                title = stringResource(R.string.settings_delete_title),
                                subtitle = stringResource(R.string.settings_delete_sub),
                                isDestructive = true,
                                showChevron = false,
                                onClick = { showDeleteConfirm = true },
                            )
                        }
                    }

                    SettingsSubPage.REPORTS_CENTER -> {
                        SettingsGroupCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                                    Spacer(Modifier.width(10.dp))
                                    Text(stringResource(R.string.settings_reports_title), style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    stringResource(R.string.settings_reports_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(
                                    onClick = { showReportDialog = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text(stringResource(R.string.settings_reports_btn))
                                }
                            }
                        }

                        SettingsSectionHeader(stringResource(R.string.settings_reports_mine, prefs.reports.size))
                        if (prefs.reports.isEmpty()) {
                            SettingsGroupCard {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(stringResource(R.string.settings_reports_empty_title), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        stringResource(R.string.settings_reports_empty_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            SettingsGroupCard {
                                prefs.reports.forEachIndexed { idx, report ->
                                    if (idx > 0) SettingsDivider()
                                    val dateStr = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(report.createdAtEpochMs))
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(report.targetName, style = MaterialTheme.typography.titleSmall)
                                            Text(report.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text("${report.reason} · $dateStr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (report.details.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(report.details, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SettingsSubPage.LABS -> {
                        SettingsGroupCard {
                            SettingsSwitchRow(
                                icon = Icons.Outlined.Science,
                                title = stringResource(R.string.settings_labs_insights_title),
                                subtitle = stringResource(R.string.settings_labs_insights_sub),
                                checked = prefs.labsSmartTasteInsights,
                                onCheckedChange = { onUpdateLabsSettings(it, null, null) },
                            )
                            SettingsDivider()
                            SettingsSwitchRow(
                                icon = Icons.Outlined.Science,
                                title = stringResource(R.string.settings_labs_heatmap_title),
                                subtitle = stringResource(R.string.settings_labs_heatmap_sub),
                                checked = prefs.labsMapHeatmapPreview,
                                onCheckedChange = { onUpdateLabsSettings(null, it, null) },
                            )
                            SettingsDivider()
                            SettingsSwitchRow(
                                icon = Icons.Outlined.Science,
                                title = stringResource(R.string.settings_labs_sparkles_title),
                                subtitle = stringResource(R.string.settings_labs_sparkles_sub),
                                checked = prefs.labsSparkleEffects,
                                onCheckedChange = { onUpdateLabsSettings(null, null, it) },
                            )
                        }
                    }

                    SettingsSubPage.SECURITY -> {
                        SettingsGroupCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(if (prefs.isVerified) BrandEmerald.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (prefs.isVerified) Icons.Outlined.CheckCircle else Icons.Outlined.Security,
                                            contentDescription = null,
                                            tint = if (prefs.isVerified) BrandEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = if (prefs.isVerified) stringResource(R.string.settings_sec_verified) else stringResource(R.string.settings_sec_guest),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            text = if (prefs.isSignedIn) {
                                                "${prefs.authProvider.localizedDisplayName()} · ${prefs.authIdentifier ?: prefs.handle}"
                                            } else {
                                                stringResource(R.string.settings_sec_guest_sub)
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (!prefs.isSignedIn) {
                                    Button(onClick = onOpenSignIn, modifier = Modifier.fillMaxWidth()) {
                                        Text(stringResource(R.string.settings_sec_verify_btn))
                                    }
                                }
                            }
                        }

                        SettingsSectionHeader(stringResource(R.string.settings_sec_protection))
                        SettingsGroupCard {
                            SettingsSwitchRow(
                                icon = Icons.Outlined.Security,
                                title = stringResource(R.string.settings_sec_2fa_title),
                                subtitle = stringResource(R.string.settings_sec_2fa_sub),
                                checked = prefs.twoFactorEnabled,
                                onCheckedChange = onSetTwoFactorEnabled,
                            )
                        }

                        SettingsSectionHeader(stringResource(R.string.settings_sec_linked, prefs.linkedAccounts.size))
                        SettingsGroupCard {
                            if (prefs.linkedAccounts.isEmpty()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(stringResource(R.string.settings_sec_linked_empty_title), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        stringResource(R.string.settings_sec_linked_empty_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                prefs.linkedAccounts.forEachIndexed { idx, acct ->
                                    if (idx > 0) SettingsDivider()
                                    SettingsActionRow(
                                        icon = Icons.Outlined.CheckCircle,
                                        title = "${acct.displayName} (${acct.handle})",
                                        subtitle = "${acct.provider.localizedDisplayName()} · ${acct.identifier}",
                                        verifiedBadge = stringResource(R.string.auth_verified_cd),
                                        showChevron = false,
                                        onClick = onOpenSignIn,
                                    )
                                }
                            }
                        }
                    }

                    SettingsSubPage.HELP_CENTER -> {
                        val faqs = listOf(
                            stringResource(R.string.settings_faq_q1) to stringResource(R.string.settings_faq_a1),
                            stringResource(R.string.settings_faq_q2) to stringResource(R.string.settings_faq_a2),
                            stringResource(R.string.settings_faq_q3) to stringResource(R.string.settings_faq_a3),
                            stringResource(R.string.settings_faq_q4) to stringResource(R.string.settings_faq_a4),
                        )
                        faqs.forEach { (q, a) ->
                            SettingsGroupCard {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(q, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Spacer(Modifier.height(6.dp))
                                    Text(a, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { activeSubPage = SettingsSubPage.REPORTS_CENTER },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.settings_report_issue_btn))
                        }
                    }

                    SettingsSubPage.TERMS_OF_SERVICE -> {
                        SettingsGroupCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(stringResource(R.string.settings_terms_title), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(R.string.settings_terms_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    SettingsSubPage.PRIVACY_POLICY -> {
                        SettingsGroupCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(stringResource(R.string.settings_privacy_policy_title), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(R.string.settings_privacy_policy_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    SettingsSubPage.ABOUT -> {
                        SettingsGroupCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text("starnook", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    text = stringResource(R.string.settings_about_summary, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    val reportSentText = stringResource(R.string.settings_reports_sent)
    if (showReportDialog) {
        val reasonInaccurate = stringResource(R.string.report_reason_inaccurate)
        val reasonClosed = stringResource(R.string.report_reason_closed)
        val reasonSpam = stringResource(R.string.report_reason_spam)
        val reasonInappropriate = stringResource(R.string.report_reason_inappropriate)
        var targetName by remember { mutableStateOf("") }
        var reason by remember(reasonInaccurate) { mutableStateOf(reasonInaccurate) }
        var details by remember { mutableStateOf("") }
        val reasons = listOf(reasonInaccurate, reasonClosed, reasonSpam, reasonInappropriate)

        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text(stringResource(R.string.settings_reports_btn)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = targetName,
                        onValueChange = { targetName = it },
                        label = { Text(stringResource(R.string.settings_report_target_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        reasons.forEach { item ->
                            FilterChip(
                                selected = reason == item,
                                onClick = { reason = item },
                                label = { Text(item) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text(stringResource(R.string.details_optional_label)) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitViolationReport(targetName, reason, details) {
                            showReportDialog = false
                            scope.launch { snackbarHostState.showSnackbar(reportSentText) }
                        }
                    },
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    val deleteDoneText = stringResource(R.string.settings_delete_done)
    if (showDeleteConfirm) {
        ConfirmDestructiveDialog(
            title = stringResource(R.string.settings_delete_confirm_title),
            message = stringResource(R.string.settings_delete_confirm_msg),
            confirmLabel = stringResource(R.string.settings_delete_confirm_btn),
            onConfirm = {
                showDeleteConfirm = false
                onDeleteAllData {
                    scope.launch { snackbarHostState.showSnackbar(deleteDoneText) }
                }
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@Composable
private fun SettingsGroupCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        modifier = Modifier.padding(horizontal = 14.dp),
    )
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
    highlightTint: Color? = null,
    valueText: String? = null,
    verifiedBadge: String? = null,
    showChevron: Boolean = true,
    onClick: () -> Unit,
) {
    val tint = when {
        isDestructive -> MaterialTheme.colorScheme.error
        highlightTint != null -> highlightTint
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = tint)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!verifiedBadge.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(50),
                color = BrandEmerald.copy(alpha = 0.16f),
            ) {
                Text(
                    text = verifiedBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = BrandEmerald,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
        } else if (!valueText.isNullOrBlank()) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SettingsRadioRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Icon(
            imageVector = if (selected) Icons.Outlined.RadioButtonChecked else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
