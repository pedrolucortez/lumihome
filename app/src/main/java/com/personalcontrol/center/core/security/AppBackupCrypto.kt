package com.personalcontrol.center.core.security

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class BackupPrefEntry(
    val key: String,
    val type: String,
    val value: String? = null,
    val stringSet: List<String>? = null,
)

@Serializable
data class BackupReminder(
    val title: String,
    val description: String = "",
    val dueDateMs: Long? = null,
    val dueTimeLabel: String? = null,
    val priority: String = "MEDIUM",
    val category: String = "Pessoal",
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val remoteId: String? = null,
    val remoteListId: String? = null,
)

@Serializable
data class BackupWidgetConfig(
    val serviceType: String,
    val isVisible: Boolean,
    val displayOrder: Int,
    val updatedAt: Long,
)

@Serializable
data class AppBackupPayload(
    val version: Int = 1,
    val exportedAtMs: Long,
    val credentials: Map<String, String> = emptyMap(),
    val tapoCameras: Map<String, String> = emptyMap(),
    val userPreferences: List<BackupPrefEntry> = emptyList(),
    val sharedPrefs: Map<String, List<BackupPrefEntry>> = emptyMap(),
    val reminders: List<BackupReminder> = emptyList(),
    val widgets: List<BackupWidgetConfig> = emptyList(),
)

@Serializable
data class EncryptedBackupEnvelope(
    val magic: String = AppBackupCrypto.MAGIC,
    val kdf: String = AppBackupCrypto.KDF_ALGO,
    val iterations: Int = AppBackupCrypto.PBKDF2_ITERATIONS,
    val salt: String,
    val iv: String,
    val ciphertext: String,
)

/**
 * Pure JVM-testable AES-256-GCM + PBKDF2-HMAC-SHA256 envelope encryption for `.lumi` backups.
 */
object AppBackupCrypto {
    const val MAGIC = "LUMI_BACKUP_V1"
    const val KDF_ALGO = "PBKDF2WithHmacSHA256"
    const val PBKDF2_ITERATIONS = 120_000
    const val MIN_PASSWORD_LENGTH = 4

    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val secureRandom = SecureRandom()

    fun encryptPayload(payload: AppBackupPayload, password: String): ByteArray {
        require(password.length >= MIN_PASSWORD_LENGTH) {
            "A senha deve ter pelo menos $MIN_PASSWORD_LENGTH caracteres."
        }
        val salt = ByteArray(SALT_BYTES).also(secureRandom::nextBytes)
        val iv = ByteArray(IV_BYTES).also(secureRandom::nextBytes)
        val key = deriveKey(password, salt, PBKDF2_ITERATIONS)

        val plainBytes = json.encodeToString(AppBackupPayload.serializer(), payload).toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(plainBytes)

        val encoder = Base64.getEncoder()
        val envelope = EncryptedBackupEnvelope(
            magic = MAGIC,
            kdf = KDF_ALGO,
            iterations = PBKDF2_ITERATIONS,
            salt = encoder.encodeToString(salt),
            iv = encoder.encodeToString(iv),
            ciphertext = encoder.encodeToString(cipherBytes),
        )
        return json.encodeToString(EncryptedBackupEnvelope.serializer(), envelope).toByteArray(Charsets.UTF_8)
    }

    fun decryptPayload(bytes: ByteArray, password: String): AppBackupPayload {
        if (bytes.isEmpty()) throw IllegalArgumentException("O arquivo selecionado está vazio (0 bytes).")
        if (password.isEmpty()) throw IllegalArgumentException("Informe a senha do backup.")
        val rawEnvelope = bytes.toString(Charsets.UTF_8).trimStart('\uFEFF').trim()
        val envelope = runCatching {
            json.decodeFromString(EncryptedBackupEnvelope.serializer(), rawEnvelope)
        }.getOrElse {
            throw IllegalArgumentException("Arquivo inválido: não é um backup .lumi (${bytes.size} bytes).", it)
        }

        if (envelope.magic != MAGIC || envelope.kdf != KDF_ALGO || envelope.iterations !in 10_000..1_000_000) {
            throw IllegalArgumentException("Arquivo de backup incompatível ou corrompido.")
        }

        val decoder = Base64.getDecoder()
        val salt = runCatching { decoder.decode(envelope.salt) }
            .getOrElse { throw IllegalArgumentException("Arquivo de backup corrompido (cabeçalho inválido).", it) }
        val iv = runCatching { decoder.decode(envelope.iv) }
            .getOrElse { throw IllegalArgumentException("Arquivo de backup corrompido (cabeçalho inválido).", it) }
        val cipherBytes = runCatching { decoder.decode(envelope.ciphertext) }
            .getOrElse { throw IllegalArgumentException("Arquivo de backup corrompido (cabeçalho inválido).", it) }
        if (salt.size < 8 || iv.size != IV_BYTES || cipherBytes.isEmpty()) {
            throw IllegalArgumentException("Arquivo de backup corrompido (cabeçalho inválido).")
        }

        fun tryDecrypt(candidate: String): ByteArray {
            val key = deriveKey(candidate, salt, envelope.iterations)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            return cipher.doFinal(cipherBytes)
        }

        val plainBytes = try {
            tryDecrypt(password)
        } catch (e: AEADBadTagException) {
            val trimmed = password.trim()
            if (trimmed != password && trimmed.isNotEmpty()) {
                try {
                    tryDecrypt(trimmed)
                } catch (retryError: AEADBadTagException) {
                    throw IllegalArgumentException(WRONG_PASSWORD_MSG, retryError)
                }
            } else {
                throw IllegalArgumentException(WRONG_PASSWORD_MSG, e)
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("Falha ao descriptografar o backup (${e.javaClass.simpleName}).", e)
        }

        return runCatching {
            json.decodeFromString(AppBackupPayload.serializer(), plainBytes.toString(Charsets.UTF_8))
        }.getOrElse {
            throw IllegalArgumentException(
                "Backup descriptografado, mas falha ao ler os dados internos (${it.javaClass.simpleName}).",
                it,
            )
        }
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGO)
            SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private const val WRONG_PASSWORD_MSG = "Senha incorreta para este backup .lumi."
}
