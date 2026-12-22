package com.personalcontrol.center.integrations.spotify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpotifyArtworkResolverTest {

    @Test
    fun normalizeArtworkUri_convertsSpotifyImageUriToHttpsCdn() {
        assertEquals(
            "https://i.scdn.co/image/ab67616d0000b273123456",
            SpotifyArtworkResolver.normalizeArtworkUri("spotify:image:ab67616d0000b273123456"),
        )
    }

    @Test
    fun normalizeArtworkUri_passesThroughHttpsAndFileUris() {
        assertEquals(
            "https://i.scdn.co/image/xyz",
            SpotifyArtworkResolver.normalizeArtworkUri("https://i.scdn.co/image/xyz"),
        )
        assertEquals(
            "file:///data/user/0/app/cache/cover.jpg",
            SpotifyArtworkResolver.normalizeArtworkUri("file:///data/user/0/app/cache/cover.jpg"),
        )
    }

    @Test
    fun normalizeArtworkUri_rejectsBlankAndUnknownSchemes() {
        assertNull(SpotifyArtworkResolver.normalizeArtworkUri(null))
        assertNull(SpotifyArtworkResolver.normalizeArtworkUri("   "))
        assertNull(SpotifyArtworkResolver.normalizeArtworkUri("invalid://foo"))
    }
}
