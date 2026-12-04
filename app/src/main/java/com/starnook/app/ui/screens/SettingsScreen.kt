package com.starnook.app.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DataSaverOn
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MotionPhotosAuto
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SupervisedUserCircle
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.starnook.app.BuildConfig
import com.starnook.app.R
import com.starnook.app.data.update.ApkInstallLaunchResult
import com.starnook.app.data.update.AppReleaseInfo
import com.starnook.app.data.update.AppUpdateManager
import com.starnook.app.data.update.UpdateCheckResult
import com.starnook.app.data.update.UpdateDownloadProgress
import com.starnook.app.domain.model.AppLanguage
import com.starnook.app.domain.model.ImageQualityMode
import com.starnook.app.domain.model.LinkedAccount
import com.starnook.app.domain.model.MenuItemEntry
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.ProfessionalAccountType
import com.starnook.app.domain.model.ProfessionalProfile
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.notifications.StarNookNotificationManager
import com.starnook.app.ui.StarNookUiState
import com.starnook.app.ui.components.AccountSwitcherSheet
import com.starnook.app.ui.components.ConfirmDestructiveDialog
import com.starnook.app.ui.components.GlobalLocationPicker
import com.starnook.app.ui.i18n.localizedDisplayName
import com.starnook.app.ui.i18n.localizedName
import com.starnook.app.ui.i18n.localizedPluralName
import com.starnook.app.ui.theme.BrandEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private enum class SettingsSubPage(val titleRes: Int) {
    MAIN(R.string.settings_title),
    LANGUAGE(R.string.settings_language),
    THEME(R.string.settings_theme),
    FEED_TUNER(R.string.settings_feed_preferences),
    NOTIFICATIONS(R.string.settings_notifications),
    MEDIA_AND_DATA(R.string.settings_media_title),
    PRIVACY_AND_DATA(R.string.settings_privacy_data),
    REPORTS_CENTER(R.string.settings_reports_center),
    LABS(R.string.settings_labs),
    SECURITY(R.string.settings_security),
    PROFESSIONAL_ACCOUNT(R.string.settings_pro_title),
    PREMIUM(R.string.settings_premium_title),
    APP_UPDATES(R.string.settings_updates_title),
    HELP_CENTER(R.string.settings_help_contact_title),
    LEGAL(R.string.settings_legal_title),
    ABOUT(R.string.settings_about_brand_title),
}

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val currentVersion: String) : UpdateUiState
    data class Available(val release: AppReleaseInfo) : UpdateUiState
    data class Downloading(val release: AppReleaseInfo, val progress: UpdateDownloadProgress) : UpdateUiState
    data class ReadyToInstall(val release: AppReleaseInfo, val apkFile: File, val needsPermission: Boolean) : UpdateUiState
    data class Failed(val message: String) : UpdateUiState
}

/**
 * Modern numbered 6-section Settings & Services hub:
 * - Zero double top-bar inset gap (outer NavHost Scaffold already owns status bar padding)
 * - Dedicated mainScrollState preserved across all sub-page navigation
 * - Instagram-style Account Switcher bottom sheet
 * - Global Country/City + GPS Location Picker
 * - Full Instagram-style Professional Account (Café/Restaurant Venue + Content Creator)
 * - Direct In-App Updater via GitHub Releases
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: StarNookUiState,
    notificationManager: StarNookNotificationManager,
    appUpdateManager: AppUpdateManager = remember { AppUpdateManager() },
    onBack: () -> Unit,
    onOpenSignIn: () -> Unit,
    onSwitchAccount: (LinkedAccount) -> Unit = {},
    onOpenSavedLists: () -> Unit = onBack,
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
        homeCountry: String?,
    ) -> Unit,
    onUpdateMediaAndDataSettings: (
        imageQuality: ImageQualityMode?,
        autoplay: Boolean?,
        dataSaver: Boolean?,
    ) -> Unit = { _, _, _ -> },
    onSaveProfessionalProfile: (ProfessionalProfile, onDone: () -> Unit) -> Unit = { _, done -> done() },
    onImportPhoto: suspend (Uri) -> String? = { null },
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
    val mainScrollState = rememberScrollState()
    var searchQuery by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showAccountSwitcher by remember { mutableStateOf(false) }
    var notifPermissionGranted by remember { mutableStateOf(notificationManager.hasNotificationPermission()) }
    var updateUiState by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    var cacheSizeBytes by remember { mutableLongStateOf(0L) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifPermissionGranted = granted || notificationManager.hasNotificationPermission()
    }

    BackHandler(enabled = activeSubPage != SettingsSubPage.MAIN) {
        activeSubPage = SettingsSubPage.MAIN
    }

    fun triggerUpdateCheck() {
        scope.launch {
            updateUiState = UpdateUiState.Checking
            updateUiState = when (val result = appUpdateManager.checkForUpdate()) {
                is UpdateCheckResult.UpdateAvailable -> UpdateUiState.Available(result.release)
                is UpdateCheckResult.UpToDate -> UpdateUiState.UpToDate(result.currentVersion)
                is UpdateCheckResult.Error -> UpdateUiState.Failed(result.message)
            }
        }
    }

    fun refreshCacheSize() {
        scope.launch {
            cacheSizeBytes = withContext(Dispatchers.IO) {
                computeDirectoryBytes(context.cacheDir)
            }
        }
    }

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        }
    }

    LaunchedEffect(activeSubPage) {
        if (activeSubPage == SettingsSubPage.MEDIA_AND_DATA) {
            refreshCacheSize()
        } else if (activeSubPage == SettingsSubPage.APP_UPDATES && updateUiState is UpdateUiState.Idle) {
            if (BuildConfig.ALLOW_DIRECT_APK_INSTALL) {
                triggerUpdateCheck()
            } else {
                updateUiState = UpdateUiState.UpToDate(BuildConfig.VERSION_NAME)
            }
        }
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

    // Zero inner WindowInsets prevents the double status-bar gap above the header
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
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
                    .padding(horizontal = 6.dp, vertical = 4.dp),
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

            if (activeSubPage == SettingsSubPage.MAIN) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(mainScrollState)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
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
                    val currentQualityLabel = when (prefs.mediaImageQuality) {
                        ImageQualityMode.HIGH -> stringResource(R.string.settings_quality_high)
                        ImageQualityMode.STANDARD -> stringResource(R.string.settings_quality_standard)
                        ImageQualityMode.DATA_SAVER -> stringResource(R.string.settings_quality_saver)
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

                    val showAccount = matches(
                        prefs.displayName, prefs.handle,
                        "account", "switch", "sign in", "security", "2fa", "linked",
                        "حساب", "تبديل", "دخول", "أمان", "compte", "changer", "sécurité", "cuenta", "konto",
                    )
                    val showPersonalization = matches(
                        "language", "dark mode", "theme", "appearance", "notifications", "feed", "city", "country", "location",
                        "لغة", "مظهر", "داكن", "إشعارات", "محتوى", "مدينة", "دولة", "موقع", "langue", "thème", "idioma", "sprache",
                    )
                    val showMedia = matches(
                        "media", "data", "image", "quality", "autoplay", "data saving", "cache", "storage",
                        "وسائط", "بيانات", "صور", "جودة", "توفير", "تخزين", "médias", "qualité", "datos",
                    )
                    val showPrivacy = matches(
                        "privacy", "cloud", "sync", "backup", "restore", "export", "delete", "labs", "blocked",
                        "خصوصية", "مزامنة", "نسخ", "مختبر", "حذف", "confidentialité", "privacidad", "datenschutz",
                    )
                    val showServices = matches(
                        "services", "saved", "collections", "lists", "professional", "creator", "business", "menu", "premium", "membership",
                        "خدمات", "محفوظات", "قوائم", "احترافي", "صانع", "أعمال", "قائمة", "اشتراك", "عضوية", "professionnel", "profesional",
                    )
                    val showSupport = matches(
                        "update", "version", "upgrade", "help", "contact", "faq", "report", "terms", "policy", "about",
                        "تحديث", "تحديثات", "إصدار", "مساعدة", "دعم", "بلاغ", "شروط", "سياسة", "حول", "aide", "mise à jour",
                    )

                    if (!showAccount && !showPersonalization && !showMedia && !showPrivacy && !showServices && !showSupport) {
                        SettingsGroupCard {
                            Text(
                                text = stringResource(R.string.settings_no_matches),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }

                    // 01 — Account & Security (with Instagram-style Switch Account)
                    if (showAccount) {
                        SettingsSectionHeader(stringResource(R.string.settings_sec_01_account))
                        SettingsGroupCard {
                            if (prefs.isSignedIn) {
                                SettingsActionRow(
                                    icon = Icons.Outlined.AccountCircle,
                                    title = prefs.displayName,
                                    subtitle = prefs.handle,
                                    verifiedBadge = if (prefs.isVerified) stringResource(R.string.auth_verified_cd) else null,
                                    onClick = { showAccountSwitcher = true },
                                )
                            } else {
                                SettingsActionRow(
                                    icon = Icons.AutoMirrored.Outlined.Login,
                                    title = stringResource(R.string.settings_sign_in_title),
                                    subtitle = stringResource(R.string.settings_sign_in_sub),
                                    onClick = onOpenSignIn,
                                )
                            }
                            SettingsDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.SupervisedUserCircle,
                                title = stringResource(R.string.account_switcher_title),
                                subtitle = if (prefs.linkedAccounts.isEmpty()) {
                                    stringResource(R.string.settings_add_account_empty)
                                } else {
                                    pluralStringResource(R.plurals.settings_add_account_count, prefs.linkedAccounts.size, prefs.linkedAccounts.size)
                                },
                                onClick = { showAccountSwitcher = true },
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
                        }
                    }

                    // 02 — Personalization
                    if (showPersonalization) {
                        SettingsSectionHeader(stringResource(R.string.settings_sec_02_personalization))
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
                            SettingsDivider()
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

                    // 03 — Media & Data Usage
                    if (showMedia) {
                        SettingsSectionHeader(stringResource(R.string.settings_sec_03_media))
                        SettingsGroupCard {
                            SettingsActionRow(
                                icon = Icons.Outlined.PhotoSizeSelectLarge,
                                title = stringResource(R.string.settings_media_title),
                                subtitle = stringResource(R.string.settings_media_sub),
                                valueText = currentQualityLabel.substringBefore(" "),
                                onClick = { activeSubPage = SettingsSubPage.MEDIA_AND_DATA },
                            )
                        }
                    }

                    // 04 — Privacy & Data
                    if (showPrivacy) {
                        SettingsSectionHeader(stringResource(R.string.settings_sec_04_privacy))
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

                    // 05 — StarNook Services (including Instagram-style Professional Account)
                    if (showServices) {
                        val pro = prefs.professionalProfile
                        SettingsSectionHeader(stringResource(R.string.settings_sec_05_services))
                        SettingsGroupCard {
                            SettingsActionRow(
                                icon = Icons.Outlined.BookmarkBorder,
                                title = stringResource(R.string.settings_saved_collections_title),
                                subtitle = stringResource(R.string.settings_saved_collections_sub),
                                valueText = stringResource(
                                    R.string.settings_saved_collections_badge,
                                    state.savedPlaceIds.size,
                                    state.collections.size,
                                ),
                                onClick = onOpenSavedLists,
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.Storefront,
                                title = stringResource(R.string.settings_pro_title),
                                subtitle = when (pro.accountType) {
                                    ProfessionalAccountType.VENUE -> {
                                        val label = pro.businessName.ifBlank { prefs.displayName }
                                        val loc = pro.city.ifBlank { prefs.homeCity }
                                        "$label · $loc"
                                    }
                                    ProfessionalAccountType.CREATOR -> {
                                        pro.creatorSpecialty.ifBlank { stringResource(R.string.settings_pro_type_creator) }
                                    }
                                    ProfessionalAccountType.PERSONAL -> stringResource(R.string.settings_pro_sub)
                                },
                                verifiedBadge = when (pro.accountType) {
                                    ProfessionalAccountType.VENUE -> stringResource(R.string.settings_pro_badge_venue)
                                    ProfessionalAccountType.CREATOR -> stringResource(R.string.settings_pro_badge_creator)
                                    ProfessionalAccountType.PERSONAL -> null
                                },
                                onClick = { activeSubPage = SettingsSubPage.PROFESSIONAL_ACCOUNT },
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.WorkspacePremium,
                                title = stringResource(R.string.settings_premium_title),
                                subtitle = stringResource(R.string.settings_premium_sub),
                                verifiedBadge = stringResource(R.string.settings_premium_free_badge),
                                onClick = { activeSubPage = SettingsSubPage.PREMIUM },
                            )
                        }
                    }

                    // 06 — Support & About (including Direct In-App Updates)
                    if (showSupport) {
                        SettingsSectionHeader(stringResource(R.string.settings_sec_06_support))
                        SettingsGroupCard {
                            SettingsActionRow(
                                icon = Icons.Outlined.SystemUpdate,
                                title = stringResource(R.string.settings_updates_title),
                                subtitle = stringResource(R.string.settings_updates_sub, BuildConfig.VERSION_NAME),
                                verifiedBadge = if (updateUiState is UpdateUiState.Available) {
                                    stringResource(R.string.settings_updates_available_badge)
                                } else {
                                    null
                                },
                                valueText = if (updateUiState is UpdateUiState.Available) null else "v${BuildConfig.VERSION_NAME}",
                                onClick = { activeSubPage = SettingsSubPage.APP_UPDATES },
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                                title = stringResource(R.string.settings_help_contact_title),
                                subtitle = stringResource(R.string.settings_help_contact_sub),
                                onClick = { activeSubPage = SettingsSubPage.HELP_CENTER },
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.Policy,
                                title = stringResource(R.string.settings_legal_title),
                                subtitle = stringResource(R.string.settings_legal_sub),
                                onClick = { activeSubPage = SettingsSubPage.LEGAL },
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.Info,
                                title = stringResource(R.string.settings_about_brand_title),
                                subtitle = stringResource(R.string.settings_about_brand_sub),
                                onClick = { activeSubPage = SettingsSubPage.ABOUT },
                            )
                        }
                    }

                    // Standalone Log Out Card
                    val logoutDoneText = stringResource(R.string.settings_logout_done)
                    val logoutAlreadyText = stringResource(R.string.settings_logout_already)
                    if (q.isEmpty() || matches("log out", "sign out", "خروج", "déconnexion", "cerrar sesión", "abmelden")) {
                        SettingsGroupCard {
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

                    // Editorial Brand Footer
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_footer_tagline),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                // Dedicated scroll container per sub-page so mainScrollState is NEVER reset!
                val subScrollState = key(activeSubPage) { rememberScrollState() }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(subScrollState)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (activeSubPage) {
                        SettingsSubPage.MAIN -> Unit

                        SettingsSubPage.MEDIA_AND_DATA -> {
                            SettingsSectionHeader(stringResource(R.string.settings_media_quality_header))
                            SettingsGroupCard {
                                val qualityItems = listOf(
                                    ImageQualityMode.HIGH to Pair(
                                        stringResource(R.string.settings_quality_high),
                                        stringResource(R.string.settings_quality_high_sub),
                                    ),
                                    ImageQualityMode.STANDARD to Pair(
                                        stringResource(R.string.settings_quality_standard),
                                        stringResource(R.string.settings_quality_standard_sub),
                                    ),
                                    ImageQualityMode.DATA_SAVER to Pair(
                                        stringResource(R.string.settings_quality_saver),
                                        stringResource(R.string.settings_quality_saver_sub),
                                    ),
                                )
                                qualityItems.forEachIndexed { idx, (mode, labels) ->
                                    if (idx > 0) SettingsDivider()
                                    SettingsRadioRow(
                                        title = labels.first,
                                        subtitle = labels.second,
                                        selected = prefs.mediaImageQuality == mode,
                                        onClick = { onUpdateMediaAndDataSettings(mode, null, mode == ImageQualityMode.DATA_SAVER) },
                                    )
                                }
                            }

                            SettingsSectionHeader(stringResource(R.string.settings_media_playback_header))
                            SettingsGroupCard {
                                SettingsSwitchRow(
                                    icon = Icons.Outlined.MotionPhotosAuto,
                                    title = stringResource(R.string.settings_autoplay_title),
                                    subtitle = stringResource(R.string.settings_autoplay_sub),
                                    checked = prefs.mediaAutoplay,
                                    onCheckedChange = { onUpdateMediaAndDataSettings(null, it, null) },
                                )
                                SettingsDivider()
                                SettingsSwitchRow(
                                    icon = Icons.Outlined.DataSaverOn,
                                    title = stringResource(R.string.settings_data_saver_title),
                                    subtitle = stringResource(R.string.settings_data_saver_sub),
                                    checked = prefs.dataSaverMode,
                                    onCheckedChange = { onUpdateMediaAndDataSettings(null, null, it) },
                                )
                            }

                            val cacheClearedText = stringResource(R.string.settings_cache_cleared)
                            val formattedMb = String.format(Locale.US, "%.1f", cacheSizeBytes / (1024.0 * 1024.0))
                            SettingsSectionHeader(stringResource(R.string.settings_storage_header))
                            SettingsGroupCard {
                                SettingsActionRow(
                                    icon = Icons.Outlined.CleaningServices,
                                    title = stringResource(R.string.settings_clear_cache_title),
                                    subtitle = stringResource(R.string.settings_cache_size_label, formattedMb),
                                    showChevron = false,
                                    onClick = {
                                        onClearImageCache {
                                            refreshCacheSize()
                                            scope.launch { snackbarHostState.showSnackbar(cacheClearedText) }
                                        }
                                    },
                                )
                            }
                        }

                        SettingsSubPage.PROFESSIONAL_ACCOUNT -> {
                            val currentPro = prefs.professionalProfile
                            var selectedType by remember(currentPro) {
                                mutableStateOf(
                                    if (currentPro.accountType == ProfessionalAccountType.PERSONAL) {
                                        ProfessionalAccountType.VENUE
                                    } else {
                                        currentPro.accountType
                                    },
                                )
                            }
                            var businessName by remember(currentPro) { mutableStateOf(currentPro.businessName) }
                            var venueCategory by remember(currentPro) { mutableStateOf(currentPro.category) }
                            var creatorSpecialty by remember(currentPro) { mutableStateOf(currentPro.creatorSpecialty) }
                            var proCountry by remember(currentPro, prefs.homeCountry) {
                                mutableStateOf(currentPro.country.ifBlank { prefs.homeCountry })
                            }
                            var proCity by remember(currentPro, prefs.homeCity) {
                                mutableStateOf(currentPro.city.ifBlank { prefs.homeCity })
                            }
                            var address by remember(currentPro) { mutableStateOf(currentPro.address) }
                            var openingHours by remember(currentPro) { mutableStateOf(currentPro.openingHours) }
                            var phone by remember(currentPro) { mutableStateOf(currentPro.phone) }
                            var website by remember(currentPro) { mutableStateOf(currentPro.website) }
                            var venuePhotos by remember(currentPro) { mutableStateOf(currentPro.venuePhotoPaths) }
                            var menuItems by remember(currentPro) { mutableStateOf(currentPro.menuItems) }
                            var newItemName by remember { mutableStateOf("") }
                            var newItemPrice by remember { mutableStateOf("") }
                            var newItemCurrency by remember { mutableStateOf("USD") }

                            val savedToast = stringResource(R.string.settings_pro_saved_toast)
                            val switchedPersonalToast = stringResource(R.string.settings_pro_switched_personal)

                            val photoPicker = rememberLauncherForActivityResult(
                                contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6),
                            ) { uris ->
                                if (uris.isNotEmpty()) {
                                    scope.launch {
                                        val imported = uris.mapNotNull { onImportPhoto(it) }
                                        if (imported.isNotEmpty()) {
                                            venuePhotos = (venuePhotos + imported).distinct().take(10)
                                        }
                                    }
                                }
                            }

                            // Hero Header
                            SettingsGroupCard {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(BrandEmerald.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Outlined.Storefront, contentDescription = null, tint = BrandEmerald)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = stringResource(R.string.settings_pro_hero_title),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            )
                                            if (currentPro.isProfessional) {
                                                Text(
                                                    text = if (currentPro.accountType == ProfessionalAccountType.VENUE) {
                                                        stringResource(R.string.settings_pro_badge_venue)
                                                    } else {
                                                        stringResource(R.string.settings_pro_badge_creator)
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = BrandEmerald,
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.settings_pro_hero_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            // Account Type Switcher: Café/Restaurant vs Content Creator
                            SettingsSectionHeader(stringResource(R.string.settings_pro_choose_type))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                FilterChip(
                                    selected = selectedType == ProfessionalAccountType.VENUE,
                                    onClick = { selectedType = ProfessionalAccountType.VENUE },
                                    label = { Text(stringResource(R.string.settings_pro_type_venue)) },
                                    modifier = Modifier.weight(1f),
                                )
                                FilterChip(
                                    selected = selectedType == ProfessionalAccountType.CREATOR,
                                    onClick = { selectedType = ProfessionalAccountType.CREATOR },
                                    label = { Text(stringResource(R.string.settings_pro_type_creator)) },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            if (selectedType == ProfessionalAccountType.VENUE) {
                                // Venue Details
                                SettingsGroupCard {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = businessName,
                                            onValueChange = { businessName = it },
                                            label = { Text(stringResource(R.string.settings_pro_venue_name_label)) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            PlaceCategory.entries.forEach { cat ->
                                                FilterChip(
                                                    selected = venueCategory == cat,
                                                    onClick = { venueCategory = cat },
                                                    label = { Text(cat.localizedName()) },
                                                )
                                            }
                                        }
                                        GlobalLocationPicker(
                                            country = proCountry,
                                            city = proCity,
                                            onLocationChanged = { c, ct ->
                                                proCountry = c
                                                proCity = ct
                                            },
                                        )
                                        OutlinedTextField(
                                            value = address,
                                            onValueChange = { address = it },
                                            label = { Text(stringResource(R.string.settings_pro_address_label)) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        OutlinedTextField(
                                            value = openingHours,
                                            onValueChange = { openingHours = it },
                                            label = { Text(stringResource(R.string.settings_pro_hours_label)) },
                                            placeholder = { Text("Mon–Sun · 08:00 – 23:00") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        OutlinedTextField(
                                            value = phone,
                                            onValueChange = { phone = it },
                                            label = { Text(stringResource(R.string.settings_pro_phone_label)) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        OutlinedTextField(
                                            value = website,
                                            onValueChange = { website = it },
                                            label = { Text(stringResource(R.string.settings_pro_website_label)) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }

                                // Venue Photos Gallery
                                SettingsSectionHeader(stringResource(R.string.settings_pro_photos_header))
                                SettingsGroupCard {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        if (venuePhotos.isNotEmpty()) {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                items(venuePhotos) { path ->
                                                    Box(
                                                        modifier = Modifier
                                                            .size(88.dp)
                                                            .clip(RoundedCornerShape(12.dp)),
                                                    ) {
                                                        AsyncImage(
                                                            model = File(path),
                                                            contentDescription = null,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize(),
                                                        )
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = Color.Black.copy(alpha = 0.65f),
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .padding(4.dp)
                                                                .size(22.dp)
                                                                .clickable { venuePhotos = venuePhotos - path },
                                                        ) {
                                                            Icon(
                                                                Icons.Outlined.Close,
                                                                contentDescription = null,
                                                                tint = Color.White,
                                                                modifier = Modifier.padding(3.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                photoPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                                )
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp),
                                        ) {
                                            Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.settings_pro_add_photos_btn))
                                        }
                                    }
                                }

                                // Menu & Prices Builder
                                SettingsSectionHeader(stringResource(R.string.settings_pro_menu_header))
                                SettingsGroupCard {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        menuItems.forEach { item ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(item.name, style = MaterialTheme.typography.titleSmall)
                                                    Text(
                                                        "${item.price} ${item.currency}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = BrandEmerald,
                                                    )
                                                }
                                                IconButton(onClick = { menuItems = menuItems.filterNot { it.id == item.id } }) {
                                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                                                }
                                            }
                                            SettingsDivider()
                                        }
                                        OutlinedTextField(
                                            value = newItemName,
                                            onValueChange = { newItemName = it },
                                            label = { Text(stringResource(R.string.settings_pro_menu_item_label)) },
                                            placeholder = { Text("Flat White / Croissant / Tagine") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            OutlinedTextField(
                                                value = newItemPrice,
                                                onValueChange = { newItemPrice = it },
                                                label = { Text(stringResource(R.string.settings_pro_menu_price_label)) },
                                                placeholder = { Text("4.50") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f),
                                            )
                                            Button(
                                                onClick = {
                                                    if (newItemName.isNotBlank() && newItemPrice.isNotBlank()) {
                                                        menuItems = menuItems + MenuItemEntry(
                                                            id = UUID.randomUUID().toString(),
                                                            name = newItemName.trim(),
                                                            price = newItemPrice.trim(),
                                                            currency = newItemCurrency,
                                                        )
                                                        newItemName = ""
                                                        newItemPrice = ""
                                                    }
                                                },
                                                enabled = newItemName.isNotBlank() && newItemPrice.isNotBlank(),
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(stringResource(R.string.settings_pro_add_menu_btn))
                                            }
                                        }
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf("USD", "EUR", "GBP", "MAD", "TRY", "AED", "SAR").forEach { curr ->
                                                FilterChip(
                                                    selected = newItemCurrency == curr,
                                                    onClick = { newItemCurrency = curr },
                                                    label = { Text(curr) },
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Content Creator Setup
                                SettingsGroupCard {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        val presets = listOf(
                                            stringResource(R.string.settings_pro_creator_coffee),
                                            stringResource(R.string.settings_pro_creator_critic),
                                            stringResource(R.string.settings_pro_creator_guide),
                                            stringResource(R.string.settings_pro_creator_photo),
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            presets.forEach { preset ->
                                                FilterChip(
                                                    selected = creatorSpecialty.equals(preset, ignoreCase = true),
                                                    onClick = { creatorSpecialty = preset },
                                                    label = { Text(preset) },
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = creatorSpecialty,
                                            onValueChange = { creatorSpecialty = it },
                                            label = { Text(stringResource(R.string.settings_pro_creator_specialty_label)) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        GlobalLocationPicker(
                                            country = proCountry,
                                            city = proCity,
                                            onLocationChanged = { c, ct ->
                                                proCountry = c
                                                proCity = ct
                                            },
                                        )
                                        OutlinedTextField(
                                            value = website,
                                            onValueChange = { website = it },
                                            label = { Text(stringResource(R.string.settings_pro_website_label)) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val updated = ProfessionalProfile(
                                        accountType = selectedType,
                                        businessName = if (selectedType == ProfessionalAccountType.VENUE) businessName else "",
                                        category = venueCategory,
                                        creatorSpecialty = if (selectedType == ProfessionalAccountType.CREATOR) creatorSpecialty else "",
                                        country = proCountry,
                                        city = proCity,
                                        address = address,
                                        openingHours = openingHours,
                                        phone = phone,
                                        website = website,
                                        venuePhotoPaths = venuePhotos,
                                        menuItems = menuItems,
                                    )
                                    onSaveProfessionalProfile(updated) {
                                        scope.launch { snackbarHostState.showSnackbar(savedToast) }
                                    }
                                },
                                enabled = (selectedType == ProfessionalAccountType.VENUE && businessName.isNotBlank()) ||
                                    (selectedType == ProfessionalAccountType.CREATOR && creatorSpecialty.isNotBlank()),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(stringResource(R.string.settings_pro_save_btn))
                            }

                            if (currentPro.isProfessional) {
                                OutlinedButton(
                                    onClick = {
                                        onSaveProfessionalProfile(ProfessionalProfile(accountType = ProfessionalAccountType.PERSONAL)) {
                                            scope.launch { snackbarHostState.showSnackbar(switchedPersonalToast) }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text(stringResource(R.string.settings_pro_switch_personal_btn))
                                }
                            }
                        }

                        SettingsSubPage.PREMIUM -> {
                            SettingsGroupCard {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(BrandEmerald.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = BrandEmerald)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = stringResource(R.string.settings_premium_hero_title),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = BrandEmerald.copy(alpha = 0.16f),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.settings_premium_free_badge),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = BrandEmerald,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.settings_premium_hero_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            val perks = listOf(
                                stringResource(R.string.settings_premium_perk_1),
                                stringResource(R.string.settings_premium_perk_2),
                                stringResource(R.string.settings_premium_perk_3),
                                stringResource(R.string.settings_premium_perk_4),
                            )
                            SettingsGroupCard {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    perks.forEach { perk ->
                                        Row(verticalAlignment = Alignment.Top) {
                                            Icon(
                                                imageVector = Icons.Outlined.AutoAwesome,
                                                contentDescription = null,
                                                tint = BrandEmerald,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(text = perk, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                        }

                        SettingsSubPage.APP_UPDATES -> {
                            SettingsGroupCard {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(BrandEmerald.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = BrandEmerald)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = stringResource(R.string.settings_updates_title),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            )
                                            Text(
                                                text = stringResource(
                                                    R.string.settings_updates_current_label,
                                                    BuildConfig.VERSION_NAME,
                                                    BuildConfig.VERSION_CODE,
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }

                                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                                    when (val st = updateUiState) {
                                        UpdateUiState.Idle, UpdateUiState.Checking -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier.padding(vertical = 6.dp),
                                            ) {
                                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                                Text(
                                                    text = stringResource(R.string.settings_updates_checking),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                )
                                            }
                                        }

                                        is UpdateUiState.UpToDate -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = BrandEmerald)
                                                Text(
                                                    text = stringResource(R.string.settings_updates_up_to_date, st.currentVersion),
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    if (BuildConfig.ALLOW_DIRECT_APK_INSTALL) {
                                                        triggerUpdateCheck()
                                                    } else {
                                                        appUpdateManager.openStoreOrReleasePage(context)
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Text(stringResource(R.string.settings_updates_check_again))
                                            }
                                        }

                                        is UpdateUiState.Available -> {
                                            val release = st.release
                                            Text(
                                                text = stringResource(R.string.settings_updates_new_version, release.versionName),
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = BrandEmerald,
                                            )
                                            if (release.releaseNotes.isNotBlank()) {
                                                Text(
                                                    text = stringResource(R.string.settings_updates_changelog),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = release.releaseNotes.take(900),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (!release.apkDownloadUrl.isNullOrBlank()) {
                                                val sizeLabel = if (release.apkSizeBytes > 0L) {
                                                    String.format(Locale.US, "%.1f", release.apkSizeBytes / (1024.0 * 1024.0))
                                                } else {
                                                    null
                                                }
                                                Button(
                                                    onClick = {
                                                        scope.launch {
                                                            updateUiState = UpdateUiState.Downloading(
                                                                release = release,
                                                                progress = UpdateDownloadProgress(0L, release.apkSizeBytes),
                                                            )
                                                            val dlResult = appUpdateManager.downloadUpdateApk(context, release) { progress ->
                                                                updateUiState = UpdateUiState.Downloading(release, progress)
                                                            }
                                                            dlResult.fold(
                                                                onSuccess = { apkFile ->
                                                                    when (val launchRes = appUpdateManager.launchApkInstaller(context, apkFile)) {
                                                                        ApkInstallLaunchResult.Launched -> {
                                                                            updateUiState = UpdateUiState.ReadyToInstall(release, apkFile, needsPermission = false)
                                                                        }
                                                                        ApkInstallLaunchResult.NeedsInstallPermission -> {
                                                                            updateUiState = UpdateUiState.ReadyToInstall(release, apkFile, needsPermission = true)
                                                                        }
                                                                        is ApkInstallLaunchResult.Error -> {
                                                                            updateUiState = UpdateUiState.Failed(launchRes.message)
                                                                        }
                                                                    }
                                                                },
                                                                onFailure = { err ->
                                                                    updateUiState = UpdateUiState.Failed(err.localizedMessage ?: "Download failed.")
                                                                },
                                                            )
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    shape = RoundedCornerShape(12.dp),
                                                ) {
                                                    Text(
                                                        text = if (sizeLabel != null) {
                                                            stringResource(R.string.settings_updates_download_btn, sizeLabel)
                                                        } else {
                                                            stringResource(R.string.settings_updates_download_btn_plain)
                                                        },
                                                    )
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = { openExternalUrl(release.htmlUrl) },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text(stringResource(R.string.settings_updates_open_release))
                                            }
                                        }

                                        is UpdateUiState.Downloading -> {
                                            val pct = (st.progress.fraction * 100f).toInt().coerceIn(0, 100)
                                            Text(
                                                text = stringResource(R.string.settings_updates_downloading, pct),
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            )
                                            LinearProgressIndicator(
                                                progress = { st.progress.fraction },
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            if (st.progress.totalBytes > 0L) {
                                                val dlMb = String.format(Locale.US, "%.1f", st.progress.downloadedBytes / (1024.0 * 1024.0))
                                                val totMb = String.format(Locale.US, "%.1f", st.progress.totalBytes / (1024.0 * 1024.0))
                                                Text(
                                                    text = "$dlMb MB / $totMb MB",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }

                                        is UpdateUiState.ReadyToInstall -> {
                                            if (st.needsPermission) {
                                                Text(
                                                    text = stringResource(R.string.settings_updates_perm_needed),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                OutlinedButton(
                                                    onClick = {
                                                        runCatching {
                                                            context.startActivity(appUpdateManager.createUnknownSourcesSettingsIntent(context))
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    shape = RoundedCornerShape(12.dp),
                                                ) {
                                                    Text(stringResource(R.string.settings_updates_open_perm_btn))
                                                }
                                            }
                                            Button(
                                                onClick = {
                                                    when (val launchRes = appUpdateManager.launchApkInstaller(context, st.apkFile)) {
                                                        ApkInstallLaunchResult.Launched -> {
                                                            updateUiState = st.copy(needsPermission = false)
                                                        }
                                                        ApkInstallLaunchResult.NeedsInstallPermission -> {
                                                            updateUiState = st.copy(needsPermission = true)
                                                        }
                                                        is ApkInstallLaunchResult.Error -> {
                                                            updateUiState = UpdateUiState.Failed(launchRes.message)
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Text(stringResource(R.string.settings_updates_install_now))
                                            }
                                        }

                                        is UpdateUiState.Failed -> {
                                            Text(
                                                text = st.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                            Button(
                                                onClick = { triggerUpdateCheck() },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Text(stringResource(R.string.settings_updates_check_again))
                                            }
                                            OutlinedButton(
                                                onClick = { openExternalUrl(AppUpdateManager.DEFAULT_RELEASES_PAGE_URL) },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Text(stringResource(R.string.settings_updates_open_release))
                                            }
                                        }
                                    }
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
                            var tunedCountry by remember(prefs.homeCountry) { mutableStateOf(prefs.homeCountry) }
                            var tunedCity by remember(prefs.homeCity) { mutableStateOf(prefs.homeCity) }
                            var tunedCats by remember(prefs.preferredCategories) { mutableStateOf(prefs.preferredCategories) }

                            SettingsSectionHeader(stringResource(R.string.location_section_header))
                            SettingsGroupCard {
                                GlobalLocationPicker(
                                    country = tunedCountry,
                                    city = tunedCity,
                                    onLocationChanged = { c, ct ->
                                        tunedCountry = c
                                        tunedCity = ct
                                    },
                                    modifier = Modifier.padding(14.dp),
                                )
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
                                    onUpdateSettingsPreferences(null, null, null, null, null, tunedCity, tunedCats, tunedCountry)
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
                                        onUpdateSettingsPreferences(null, null, enabled, null, null, null, null, null)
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
                                        onUpdateSettingsPreferences(null, null, null, enabled, null, null, null, null)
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
                                        onUpdateSettingsPreferences(null, null, null, null, enabled, null, null, null)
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
                                                placeName = sampleNearbyPlace?.name ?: "Neighborhood Café",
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
                                        onUpdateSettingsPreferences(it, null, null, null, null, null, null, null)
                                    },
                                )
                                SettingsDivider()
                                SettingsSwitchRow(
                                    icon = Icons.Outlined.Visibility,
                                    title = stringResource(R.string.settings_show_taste_title),
                                    subtitle = stringResource(R.string.settings_show_taste_sub),
                                    checked = prefs.showTasteScoreOnProfile,
                                    onCheckedChange = {
                                        onUpdateSettingsPreferences(null, it, null, null, null, null, null, null)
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
                                            onClick = { showAccountSwitcher = true },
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
                            SettingsGroupCard {
                                SettingsActionRow(
                                    icon = Icons.Outlined.Flag,
                                    title = stringResource(R.string.settings_reports_center),
                                    subtitle = stringResource(R.string.settings_reports_sub),
                                    onClick = { activeSubPage = SettingsSubPage.REPORTS_CENTER },
                                )
                            }
                            OutlinedButton(
                                onClick = { openExternalUrl("https://github.com/Safeman-nassiry/starnook/issues") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.settings_report_issue_btn))
                            }
                        }

                        SettingsSubPage.LEGAL -> {
                            var selectedTab by remember { mutableIntStateOf(0) }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    label = { Text(stringResource(R.string.settings_terms)) },
                                    leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                )
                                FilterChip(
                                    selected = selectedTab == 1,
                                    onClick = { selectedTab = 1 },
                                    label = { Text(stringResource(R.string.settings_privacy_policy)) },
                                    leadingIcon = { Icon(Icons.Outlined.Policy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                )
                            }
                            SettingsGroupCard {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = if (selectedTab == 0) {
                                            stringResource(R.string.settings_terms_title)
                                        } else {
                                            stringResource(R.string.settings_privacy_policy_title)
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = if (selectedTab == 0) {
                                            stringResource(R.string.settings_terms_body)
                                        } else {
                                            stringResource(R.string.settings_privacy_policy_body)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { openExternalUrl("https://safeman-nassiry.github.io/starnook/") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.settings_open_website))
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
                                        text = stringResource(R.string.settings_footer_tagline),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = BrandEmerald,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_about_summary, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            SettingsGroupCard {
                                SettingsActionRow(
                                    icon = Icons.Outlined.SystemUpdate,
                                    title = stringResource(R.string.settings_updates_title),
                                    subtitle = stringResource(R.string.settings_updates_sub, BuildConfig.VERSION_NAME),
                                    onClick = { activeSubPage = SettingsSubPage.APP_UPDATES },
                                )
                                SettingsDivider()
                                SettingsActionRow(
                                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                                    title = stringResource(R.string.settings_open_website),
                                    subtitle = "safeman-nassiry.github.io/starnook",
                                    showChevron = false,
                                    onClick = { openExternalUrl("https://safeman-nassiry.github.io/starnook/") },
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    if (showAccountSwitcher) {
        AccountSwitcherSheet(
            preferences = prefs,
            onSwitchAccount = onSwitchAccount,
            onAddAccount = onOpenSignIn,
            onDismiss = { showAccountSwitcher = false },
        )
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

private fun computeDirectoryBytes(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    var total = 0L
    dir.walkTopDown().forEach { f ->
        if (f.isFile) total += f.length()
    }
    return total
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
