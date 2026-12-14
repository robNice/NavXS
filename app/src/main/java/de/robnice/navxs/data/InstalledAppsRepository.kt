package de.robnice.navxs.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import android.util.Log
import de.robnice.navxs.data.models.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class InstalledAppsRepository(private val context: Context) {
    suspend fun loadApps(): List<InstalledAppInfo> {
        return withContext(Dispatchers.IO) {
            val packageManager = context.packageManager
            val iconMaximumPx = (AppIconMaximumDp * context.resources.displayMetrics.density).roundToInt()
            packageManager.getInstalledApplications(0)
                .map { appInfo ->
                    val systemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val safeLabel = runCatching {
                        packageManager.getApplicationLabel(appInfo).toString()
                    }.getOrElse {
                        Log.w(TAG, "Failed to load label for ${appInfo.packageName}", it)
                        appInfo.packageName
                    }
                    InstalledAppInfo(
                        appName = safeLabel,
                        packageName = appInfo.packageName,
                        icon = loadSafeIcon(appInfo, iconMaximumPx),
                        systemApp = systemApp
                    )
                }
                .filterNot { it.packageName == context.packageName }
                .sortedBy { it.appName.lowercase() }
        }
    }

    private fun loadSafeIcon(appInfo: ApplicationInfo, maximumPx: Int): Drawable? {
        if (appInfo.packageName == "com.android.systemui") {
            Log.w(TAG, "Skipping icon load for ${appInfo.packageName} due to resource failures")
            return null
        }
        return runCatching {
            normalizeAppIcon(
                resources = context.resources,
                drawable = context.packageManager.getApplicationIcon(appInfo),
                maximumPx = maximumPx
            )
        }.getOrElse {
            Log.w(TAG, "Failed to load icon for ${appInfo.packageName}", it)
            null
        }
    }

    private companion object {
        const val TAG = "InstalledAppsRepo"

        /** Largest size an app icon is displayed at (40 dp) plus headroom. */
        const val AppIconMaximumDp = 48f
    }
}
