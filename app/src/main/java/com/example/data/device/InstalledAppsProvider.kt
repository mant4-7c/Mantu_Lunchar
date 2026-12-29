package com.example.data.device

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.core.logging.LauncherErrorLogger
import com.example.data.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Play-policy compliant app discovery using ACTION_MAIN + CATEGORY_LAUNCHER <queries> filter
 * and smooth HUD-viewport clip-reveal/scale-up Activity launch transitions.
 */
class InstalledAppsProvider(private val context: Context) {

    suspend fun loadInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        try {
            val pm = context.packageManager
            val queryIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(queryIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(queryIntent, 0)
            }

            resolveInfos
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                    val icon = runCatching { info.loadIcon(pm) }.getOrNull()
                    InstalledAppInfo(packageName = pkg, label = label, icon = icon)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        } catch (e: Exception) {
            LauncherErrorLogger.record("ERROR", "AppDiscovery", "Failed to query launchable apps", e.message ?: "")
            emptyList()
        }
    }

    /**
     * Launches the target app smoothly expanding from the center HUD viewport using
     * ActivityOptions.makeClipRevealAnimation / makeScaleUpAnimation when an Activity is provided.
     */
    fun launchApp(packageName: String, hostActivity: Activity? = null): Long? {
        val startNanos = System.nanoTime()
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val rootView = hostActivity?.window?.decorView
                if (hostActivity != null && rootView != null && rootView.width > 0 && rootView.height > 0) {
                    val startX = (rootView.width * 0.12f).toInt()
                    val startY = (rootView.height * 0.24f).toInt()
                    val width = (rootView.width * 0.76f).toInt().coerceAtLeast(120)
                    val height = (rootView.height * 0.34f).toInt().coerceAtLeast(120)
                    val options = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        ActivityOptions.makeClipRevealAnimation(rootView, startX, startY, width, height)
                    } else {
                        ActivityOptions.makeScaleUpAnimation(rootView, startX, startY, width, height)
                    }
                    hostActivity.startActivity(intent, options.toBundle())
                } else {
                    context.startActivity(intent)
                }
                ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(1L)
            } else {
                LauncherErrorLogger.record("WARN", "AppLaunch", "No launch intent for $packageName")
                null
            }
        } catch (e: Exception) {
            LauncherErrorLogger.record("ERROR", "AppLaunch", "Failed launching $packageName", e.message ?: "")
            null
        }
    }

    fun openAppInfo(packageName: String): Boolean = runCatching {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
