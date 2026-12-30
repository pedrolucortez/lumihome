package com.personalcontrol.center.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class S3SigV4AndManifestTest {
    @Test
    fun resolveObjectKeyAvoidsDoublePrefix() {
        assertEquals("lumihome/latest.json", S3SigV4Signer.resolveObjectKey("lumihome/", "latest.json"))
        assertEquals("lumihome/latest.json", S3SigV4Signer.resolveObjectKey("lumihome", "latest.json"))
        assertEquals("lumihome/releases/app.apk", S3SigV4Signer.resolveObjectKey("lumihome/", "lumihome/releases/app.apk"))
        assertEquals("latest.json", S3SigV4Signer.resolveObjectKey("", "/latest.json"))
    }

    @Test
    fun signGetProducesDeterministicPathStyleSigV4Request() {
        val cfg = S3Config(
            endpoint = "https://storage.paulotorricelli.com.br",
            region = "us-east-1",
            bucket = "apps",
            prefix = "lumihome/",
            accessKey = "TESTACCESSKEY",
            secretKey = "TESTSECRETKEY",
        )
        val fixed = Instant.parse("2026-12-30T14:00:00Z")
        val signed1 = S3SigV4Signer.signGet(cfg, "lumihome/latest.json", fixed)
        val signed2 = S3SigV4Signer.signGet(cfg, "lumihome/latest.json", fixed)

        assertEquals("https://storage.paulotorricelli.com.br/apps/lumihome/latest.json", signed1.url)
        assertEquals(signed1.headers, signed2.headers)
        assertEquals("20261230T140000Z", signed1.headers["x-amz-date"])
        assertEquals(S3SigV4Signer.EMPTY_PAYLOAD_SHA256, signed1.headers["x-amz-content-sha256"])

        val auth = signed1.headers["Authorization"].orEmpty()
        assertTrue(auth.startsWith("AWS4-HMAC-SHA256 Credential=TESTACCESSKEY/20261230/us-east-1/s3/aws4_request, "))
        assertTrue(auth.contains("SignedHeaders=host;x-amz-content-sha256;x-amz-date, Signature="))
        val sig = auth.substringAfter("Signature=")
        assertEquals(64, sig.length)
    }

    @Test
    fun manifestParserValidatesAndComparesVersions() {
        val raw = """
            {
              "versionCode": 5,
              "versionName": "1.0.5",
              "apkKey": "releases/lumihome-1.0.5-5.apk",
              "sha256": "ABCDEF0123",
              "sizeBytes": 12345678,
              "publishedAt": "2026-12-30T14:00:00Z",
              "releaseNotes": "Melhorias gerais"
            }
        """.trimIndent()

        val manifest = AppUpdateManifestParser.parse(raw)
        assertNotNull(manifest)
        assertEquals(5, manifest!!.versionCode)
        assertEquals("1.0.5", manifest.versionName)
        assertEquals("abcdef0123", manifest.sha256)
        assertTrue(AppUpdateManifestParser.isNewer(manifest, 2))
        assertFalse(AppUpdateManifestParser.isNewer(manifest, 5))
        assertFalse(AppUpdateManifestParser.isNewer(manifest, 6))

        assertNull(AppUpdateManifestParser.parse("""{"versionCode":0,"versionName":"1.0","apkKey":"a.apk"}"""))
        assertNull(AppUpdateManifestParser.parse("invalid json"))
    }
}
