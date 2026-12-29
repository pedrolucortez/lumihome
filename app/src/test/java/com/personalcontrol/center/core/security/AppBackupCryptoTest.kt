package com.personalcontrol.center.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBackupCryptoTest {
    private val samplePayload = AppBackupPayload(
        version = 1,
        exportedAtMs = 1_766_960_000_000L,
        credentials = mapOf(
            "lumi_home_url" to "https://casa.example.com",
            "lumi_home_token" to "eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.secret",
            "redmine_api_key" to "abc123redmine",
        ),
        tapoCameras = mapOf(
            "tapo_0" to "Sala|192.168.0.50|user|pass",
        ),
        userPreferences = listOf(
            BackupPrefEntry("standby_mode_enabled", "bool", "true"),
            BackupPrefEntry("manual_brightness", "float", "0.75"),
            BackupPrefEntry("visible_widgets", "string_set", stringSet = listOf("REDMINE", "SPOTIFY")),
        ),
        sharedPrefs = mapOf(
            "lumi_home_ui" to listOf(
                BackupPrefEntry("profile", "string", "Pedro"),
                BackupPrefEntry("home_config", "string", """{"panelWallpaper":"original"}"""),
            ),
        ),
        reminders = listOf(
            BackupReminder(
                title = "Comprar café",
                description = "Torra média",
                dueDateMs = 1_767_000_000_000L,
                dueTimeLabel = "09:00",
                priority = "HIGH",
                category = "Casa",
                createdAt = 1_766_950_000_000L,
                updatedAt = 1_766_955_000_000L,
            ),
        ),
        widgets = listOf(
            BackupWidgetConfig("REDMINE", true, 0, 1_766_950_000_000L),
        ),
    )

    @Test
    fun roundTripPreservesAllData() {
        val encrypted = AppBackupCrypto.encryptPayload(samplePayload, "senhaSegura123")
        val rawText = encrypted.toString(Charsets.UTF_8)
        assertFalse("Plaintext secret should not appear in envelope", rawText.contains("abc123redmine"))
        assertFalse("Plaintext Tapo password should not appear in envelope", rawText.contains("192.168.0.50"))

        val decrypted = AppBackupCrypto.decryptPayload(encrypted, "senhaSegura123")
        assertEquals(samplePayload, decrypted)
    }

    @Test
    fun encryptionUsesFreshSaltAndIvEachTime() {
        val first = AppBackupCrypto.encryptPayload(samplePayload, "1234")
        val second = AppBackupCrypto.encryptPayload(samplePayload, "1234")
        assertFalse(first.contentEquals(second))
    }

    @Test
    fun wrongPasswordFailsWithFriendlyError() {
        val encrypted = AppBackupCrypto.encryptPayload(samplePayload, "correta")
        val err = runCatching { AppBackupCrypto.decryptPayload(encrypted, "errada") }.exceptionOrNull()
        assertTrue(err is IllegalArgumentException)
        assertEquals("Senha incorreta para este backup .lumi.", err?.message)
    }

    @Test
    fun tamperedFileFailsAuthentication() {
        val encrypted = AppBackupCrypto.encryptPayload(samplePayload, "minhaSenha")
        val text = encrypted.toString(Charsets.UTF_8)
        val tampered = text.replace("LUMI_BACKUP_V1", "LUMI_BACKUP_X1").toByteArray(Charsets.UTF_8)
        val err = runCatching { AppBackupCrypto.decryptPayload(tampered, "minhaSenha") }.exceptionOrNull()
        assertTrue(err is IllegalArgumentException)
        assertEquals("Arquivo de backup incompatível ou corrompido.", err?.message)
    }

    @Test
    fun emptyFileReportsExplicitError() {
        val err = runCatching { AppBackupCrypto.decryptPayload(ByteArray(0), "1234") }.exceptionOrNull()
        assertTrue(err is IllegalArgumentException)
        assertEquals("O arquivo selecionado está vazio (0 bytes).", err?.message)
    }

    @Test
    fun decryptHandlesBomAndOuterWhitespace() {
        val encrypted = AppBackupCrypto.encryptPayload(samplePayload, "senhaSegura123")
        val withBom = ("\uFEFF  " + encrypted.toString(Charsets.UTF_8) + "\n").toByteArray(Charsets.UTF_8)
        val decrypted = AppBackupCrypto.decryptPayload(withBom, "senhaSegura123")
        assertEquals(samplePayload, decrypted)
    }

    @Test
    fun trailingSpaceInPasswordFallsBackToTrim() {
        val encrypted = AppBackupCrypto.encryptPayload(samplePayload, "senhaSegura123")
        val decrypted = AppBackupCrypto.decryptPayload(encrypted, "senhaSegura123 ")
        assertEquals(samplePayload, decrypted)
    }

    @Test
    fun shortPasswordIsRejected() {
        val err = runCatching { AppBackupCrypto.encryptPayload(samplePayload, "123") }.exceptionOrNull()
        assertTrue(err is IllegalArgumentException)
    }
}
