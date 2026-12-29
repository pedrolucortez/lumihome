package com.personalcontrol.center.core.common

import com.personalcontrol.center.feature.lumihome.HomeConfig
import com.personalcontrol.center.feature.lumihome.PanelGridTile
import com.personalcontrol.center.feature.lumihome.PanelWidget
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class InstalledAppsHelperTest {

    @Test
    fun encodeAndParseAppGroupDeduplicatesTrimsAndCapsAtFour() {
        val raw = listOf(
            " com.android.vending ",
            "com.netflix.mediaclient",
            "",
            "com.netflix.mediaclient",
            "com.spotify.music",
            "com.google.android.youtube",
            "com.android.chrome",
        )
        val encoded = InstalledAppsHelper.encodeAppGroup(raw)
        assertEquals(
            "com.android.vending,com.netflix.mediaclient,com.spotify.music,com.google.android.youtube",
            encoded,
        )
        assertEquals(
            listOf(
                "com.android.vending",
                "com.netflix.mediaclient",
                "com.spotify.music",
                "com.google.android.youtube",
            ),
            InstalledAppsHelper.parseAppGroup(encoded),
        )
    }

    @Test
    fun parseAppGroupHandlesBlankAndRoundTripsInsideHomeConfig() {
        assertEquals(emptyList<String>(), InstalledAppsHelper.parseAppGroup(""))
        assertEquals(emptyList<String>(), InstalledAppsHelper.parseAppGroup(" , , "))

        val encoded = InstalledAppsHelper.encodeAppGroup(
            listOf("com.android.vending", "com.netflix.mediaclient"),
        )
        val config = HomeConfig(
            panelLayout = listOf(
                PanelGridTile(
                    uid = "apps_1",
                    kind = "widget",
                    col = 0,
                    row = 2,
                    colSpan = 1,
                    rowSpan = 1,
                    styleKey = "widget1",
                    widget = PanelWidget(type = "app_group", id = encoded),
                ),
            ),
        )
        val serialized = Json.encodeToString(config)
        val decoded = Json.decodeFromString<HomeConfig>(serialized)
        val decodedWidget = decoded.panelLayout!!.first().widget!!
        assertEquals("app_group", decodedWidget.type)
        assertEquals(
            listOf("com.android.vending", "com.netflix.mediaclient"),
            InstalledAppsHelper.parseAppGroup(decodedWidget.id),
        )
    }
}
