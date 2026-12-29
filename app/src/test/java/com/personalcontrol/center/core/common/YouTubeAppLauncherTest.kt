package com.personalcontrol.center.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class YouTubeAppLauncherTest {
    @Test
    fun launcherUsesOfficialPackageAndHttpsFallback() {
        assertEquals("com.google.android.youtube", YouTubeAppLauncher.YOUTUBE_PACKAGE)
        assertEquals("https://www.youtube.com", YouTubeAppLauncher.YOUTUBE_FALLBACK_URL)
    }
}
