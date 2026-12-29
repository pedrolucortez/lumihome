package com.personalcontrol.center.core.common

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Helpers to inspect and request the Android default Home (Launcher) role
 * without locking the user out of Samsung One UI Home or Android Settings.
 */
object HomeLauncherHelper {
    fun isHomeIntent(action: String?, categories: Set<String>?): Boolean =
        action == Intent.ACTION_MAIN && categories?.contains(Intent.CATEGORY_HOME) == true

    fun isHomeIntent(intent: Intent?): Boolean =
        isHomeIntent(intent?.action, intent?.categories)

    fun isDefaultHome(context: Context): Boolean {
        val roleHeld = runCatching {
            val roleManager = context.getSystemService(RoleManager::class.java)
            roleManager != null && roleManager.isRoleHeld(RoleManager.ROLE_HOME)
        }.getOrDefault(false)
        if (roleHeld) return true

        return runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName == context.packageName
        }.getOrDefault(false)
    }

    fun createSetDefaultHomeIntent(context: Context): Intent {
        if (!isDefaultHome(context)) {
            val roleIntent = runCatching {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
                } else {
                    null
                }
            }.getOrNull()
            if (roleIntent != null) return roleIntent
        }
        return Intent(Settings.ACTION_HOME_SETTINGS)
    }

    fun openHomeSettings(context: Context): Boolean {
        val homeSettings = runCatching {
            context.startActivity(
                Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)
        return if (homeSettings) true else openAndroidSettings(context)
    }

    fun openAndroidSettings(context: Context): Boolean = runCatching {
        context.startActivity(
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    }.getOrDefault(false)
}
