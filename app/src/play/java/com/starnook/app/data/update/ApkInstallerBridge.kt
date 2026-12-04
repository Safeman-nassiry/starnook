package com.starnook.app.data.update

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import java.io.File

internal object ApkInstallerBridge {

    fun launchApkInstaller(context: Context, apkFile: File): ApkInstallLaunchResult {
        openStoreOrReleasePage(context, AppUpdateManager.DEFAULT_PLAY_STORE_URL)
        return ApkInstallLaunchResult.Launched
    }

    fun createUnknownSourcesSettingsIntent(context: Context): Intent =
        Intent(Intent.ACTION_VIEW, AppUpdateManager.DEFAULT_PLAY_STORE_URL.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun openStoreOrReleasePage(context: Context, releasePageUrl: String) {
        val appId = context.packageName.removeSuffix(".debug")
        val marketIntent = Intent(Intent.ACTION_VIEW, "market://details?id=$appId".toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedMarket = runCatching {
            context.startActivity(marketIntent)
        }.isSuccess
        if (!openedMarket) {
            runCatching {
                context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        "https://play.google.com/store/apps/details?id=$appId".toUri(),
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
            }
        }
    }
}
