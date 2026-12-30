package com.personalcontrol.center.core.common

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
)

object InstalledAppsHelper {
    const val MAX_GROUP_APPS = 4
    private const val GROUP_SEPARATOR = ","
    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()
    private val labelCache = ConcurrentHashMap<String, String>()
    @Volatile private var cachedApps: List<InstalledAppInfo>? = null

    fun getCachedLaunchableApps(): List<InstalledAppInfo>? = cachedApps

    fun loadLaunchableApps(context: Context, forceRefresh: Boolean = false): List<InstalledAppInfo> {
        if (!forceRefresh) {
            cachedApps?.let { return it }
        } else {
            iconCache.clear()
            labelCache.clear()
        }
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        val selfPkg = context.packageName
        val loaded = activities
            .mapNotNull { resolveInfo ->
                val pkg = resolveInfo.activityInfo?.packageName?.takeIf { it.isNotBlank() && it != selfPkg }
                    ?: return@mapNotNull null
                val label = runCatching { resolveInfo.loadLabel(pm).toString().trim() }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: pkg.substringAfterLast('.')
                labelCache[pkg] = label
                InstalledAppInfo(packageName = pkg, label = label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
        cachedApps = loaded
        return loaded
    }

    fun warmUpCache(context: Context) {
        val apps = loadLaunchableApps(context, forceRefresh = false)
        apps.take(40).forEach { app ->
            loadAppIcon(context, app.packageName)
        }
    }

    fun loadAppLabel(context: Context, packageName: String): String? {
        if (packageName.isBlank()) return null
        labelCache[packageName]?.let { return it }
        val pm = context.packageManager
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(info).toString().trim().takeIf { it.isNotBlank() }
        }.getOrNull()?.also { label ->
            labelCache[packageName] = label
        }
    }

    fun cachedIcon(packageName: String): ImageBitmap? = iconCache[packageName]

    fun loadAppIcon(context: Context, packageName: String, sizePx: Int = 96): ImageBitmap? {
        if (packageName.isBlank()) return null
        iconCache[packageName]?.let { return it }
        return runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawable.toBitmap(width = sizePx, height = sizePx).asImageBitmap()
        }.getOrNull()?.also { bitmap ->
            iconCache[packageName] = bitmap
        }
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        if (packageName.isBlank()) return false
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
        }.isSuccess
    }

    fun encodeAppGroup(packages: List<String>): String =
        packages
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_GROUP_APPS)
            .joinToString(GROUP_SEPARATOR)

    fun parseAppGroup(encoded: String): List<String> =
        encoded
            .split(GROUP_SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_GROUP_APPS)
}

@Composable
fun rememberAppIcon(packageName: String): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState(
        initialValue = InstalledAppsHelper.cachedIcon(packageName),
        key1 = packageName,
    ) {
        if (value == null && packageName.isNotBlank()) {
            value = withContext(Dispatchers.IO) {
                InstalledAppsHelper.loadAppIcon(context, packageName)
            }
        }
    }
    return bitmap
}
