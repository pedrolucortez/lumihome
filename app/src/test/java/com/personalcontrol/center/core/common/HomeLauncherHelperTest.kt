package com.personalcontrol.center.core.common

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLauncherHelperTest {
    @Test
    fun isHomeIntentMatchesOnlyMainWithHomeCategory() {
        assertTrue(HomeLauncherHelper.isHomeIntent(Intent.ACTION_MAIN, setOf(Intent.CATEGORY_HOME)))
        assertTrue(
            HomeLauncherHelper.isHomeIntent(
                Intent.ACTION_MAIN,
                setOf(Intent.CATEGORY_DEFAULT, Intent.CATEGORY_HOME),
            ),
        )
        assertFalse(HomeLauncherHelper.isHomeIntent(Intent.ACTION_MAIN, setOf(Intent.CATEGORY_LAUNCHER)))
        assertFalse(HomeLauncherHelper.isHomeIntent(Intent.ACTION_VIEW, setOf(Intent.CATEGORY_HOME)))
        assertFalse(HomeLauncherHelper.isHomeIntent(null, setOf(Intent.CATEGORY_HOME)))
        assertFalse(HomeLauncherHelper.isHomeIntent(Intent.ACTION_MAIN, null))
    }
}
