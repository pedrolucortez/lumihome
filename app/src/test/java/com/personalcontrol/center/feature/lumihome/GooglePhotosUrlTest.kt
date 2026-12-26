package com.personalcontrol.center.feature.lumihome

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GooglePhotosUrlTest {
    @Test fun acceptsGoogleEndpoints() {
        assertTrue(GooglePhotosRepository.isGoogleUrl("https://www.google.com/device"))
        assertTrue(GooglePhotosRepository.isGoogleUrl("https://photos.google.com/settings"))
        assertTrue(GooglePhotosRepository.isPhotoUrl("https://lh3.googleusercontent.com/p/photo"))
    }

    @Test fun rejectsForeignOrInsecureUrls() {
        listOf("http://www.google.com/device", "https://google.com.evil.test",
            "https://google.com@evil.test", "https://www.google.com:8080").forEach {
            assertFalse(GooglePhotosRepository.isGoogleUrl(it))
        }
        assertFalse(GooglePhotosRepository.isPhotoUrl("https://googleusercontent.com.evil.test/photo"))
        assertFalse(GooglePhotosRepository.isPhotoUrl("https://evil.test/photo"))
    }
}
