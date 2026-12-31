package com.personalcontrol.center.feature.lumihome

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelCameraSelectionTest {

    private val cameras = listOf(
        PanelCameraSource(id = "cam_1", name = "Frente"),
        PanelCameraSource(id = "cam_2", name = "Fundos"),
        PanelCameraSource(id = "cam_3", name = "Garagem"),
    )

    @Test
    fun resolveSelectedCameraIndex_restoresSavedCameraOrFallsBackToZero() {
        assertEquals(0, resolveSelectedCameraIndex(emptyList(), "cam_1"))
        assertEquals(0, resolveSelectedCameraIndex(cameras, null))
        assertEquals(0, resolveSelectedCameraIndex(cameras, "cam_removed"))
        assertEquals(1, resolveSelectedCameraIndex(cameras, "cam_2"))
        assertEquals(2, resolveSelectedCameraIndex(cameras, "cam_3"))
    }

    @Test
    fun nextCameraId_wrapsForwardAndBackwardAndHandlesSingleCamera() {
        assertNull(nextCameraId(emptyList(), null, 1))
        assertNull(nextCameraId(listOf(cameras.first()), "cam_1", 1))
        assertEquals("cam_2", nextCameraId(cameras, "cam_1", 1))
        assertEquals("cam_1", nextCameraId(cameras, "cam_3", 1))
        assertEquals("cam_3", nextCameraId(cameras, "cam_1", -1))
        assertEquals("cam_1", nextCameraId(cameras, "cam_2", -1))
    }

    @Test
    fun homeConfig_serializesIndependentSelectionsPerTileAndHandlesLegacyJson() {
        val json = Json { ignoreUnknownKeys = true }

        val original = HomeConfig(
            cameraTileSelections = mapOf(
                "camera_default" to "cam_1",
                "camera_2" to "cam_2",
            ),
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<HomeConfig>(encoded)
        assertEquals("cam_1", decoded.cameraTileSelections["camera_default"])
        assertEquals("cam_2", decoded.cameraTileSelections["camera_2"])

        val legacyDecoded = json.decodeFromString<HomeConfig>("""{"homeTitle":"Casa"}""")
        assertTrue(legacyDecoded.cameraTileSelections.isEmpty())
    }
}
