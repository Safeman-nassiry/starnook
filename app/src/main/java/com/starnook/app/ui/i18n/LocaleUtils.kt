package com.starnook.app.ui.i18n

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.starnook.app.domain.model.AppLanguage
import java.util.Locale

@Composable
fun ProvideAppLocale(
    appLanguage: AppLanguage,
    content: @Composable () -> Unit,
) {
    val baseContext = LocalContext.current
    val currentConfig = LocalConfiguration.current
    val currentRegistryOwner = LocalActivityResultRegistryOwner.current
    val currentBackOwner = LocalOnBackPressedDispatcherOwner.current

    val targetLocale = remember(appLanguage) {
        val tag = appLanguage.languageTag
        if (tag == null) {
            Resources.getSystem().configuration.locales[0] ?: Locale.getDefault()
        } else {
            Locale.Builder().setLanguage(tag).build()
        }
    }

    val layoutDirection = remember(targetLocale) {
        if (targetLocale.language.equals("ar", ignoreCase = true)) {
            LayoutDirection.Rtl
        } else {
            LayoutDirection.Ltr
        }
    }

    val localizedContext = remember(baseContext, currentConfig, targetLocale) {
        Locale.setDefault(targetLocale)
        val newConfig = Configuration(currentConfig).apply {
            setLocale(targetLocale)
            setLayoutDirection(targetLocale)
        }
        val configContext = baseContext.createConfigurationContext(newConfig)
        LocalizedContextWrapper(
            baseActivityContext = baseContext,
            resourceContext = configContext,
        )
    }

    val localizedConfig = remember(localizedContext) {
        localizedContext.resources.configuration
    }

    val provided = buildList<ProvidedValue<*>> {
        add(LocalContext provides localizedContext)
        add(LocalConfiguration provides localizedConfig)
        add(LocalLayoutDirection provides layoutDirection)
        val resolvedRegistryOwner = currentRegistryOwner ?: (baseContext as? ActivityResultRegistryOwner)
        if (resolvedRegistryOwner != null) {
            add(LocalActivityResultRegistryOwner provides resolvedRegistryOwner)
        }
        val resolvedBackOwner = currentBackOwner ?: (baseContext as? OnBackPressedDispatcherOwner)
        if (resolvedBackOwner != null) {
            add(LocalOnBackPressedDispatcherOwner provides resolvedBackOwner)
        }
    }

    CompositionLocalProvider(values = provided.toTypedArray()) {
        content()
    }
}

/**
 * Wraps the Activity baseContext (preserving Activity, Lifecycle, and ActivityResultRegistry lookups)
 * while overriding Resources and Assets from the locale-configured context.
 */
private class LocalizedContextWrapper(
    baseActivityContext: Context,
    private val resourceContext: Context,
) : ContextWrapper(baseActivityContext) {
    override fun getResources(): Resources = resourceContext.resources
    override fun getAssets(): AssetManager = resourceContext.assets
    override fun createConfigurationContext(overrideConfiguration: Configuration): Context =
        resourceContext.createConfigurationContext(overrideConfiguration)
}
