package com.personalcontrol.center.core.common

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri

/**
 * Launches the official YouTube app (com.google.android.youtube) directly.
 */
object YouTubeAppLauncher {
    const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    const val YOUTUBE_FALLBACK_URL = "https://www.youtube.com"

    fun open(context: Context): Boolean {
        val host = findActivity(context) ?: context
        val intent = (context.packageManager.getLaunchIntentForPackage(YOUTUBE_PACKAGE)
            ?: Intent(Intent.ACTION_VIEW, Uri.parse(YOUTUBE_FALLBACK_URL))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val options = ActivityOptions.makeBasic().setLaunchBounds(null).toBundle()

        val launchedWithOptions = runCatching {
            host.startActivity(intent, options)
            true
        }.getOrDefault(false)
        if (launchedWithOptions) return true

        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun findActivity(context: Context): Activity? =
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()
}
