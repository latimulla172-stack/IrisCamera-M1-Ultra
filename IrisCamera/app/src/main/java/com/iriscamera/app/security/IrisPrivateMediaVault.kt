package com.iriscamera.app.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.KeyStore
import java.security.KeyFactory
import android.security.keystore.KeyInfo
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Local encrypted-copy vault. The Android Keystore key is non-exportable and AES-256-GCM
 * authenticates encrypted content. This does not silently encrypt the public camera album;
 * callers must explicitly import a copy into this vault.
 */
class IrisPrivateMediaVault(context: Context) {
    private val appContext = context.applicationContext
    private val vaultDirectory = File(appContext.filesDir, "private_media_v1")
    val isInitialized: Boolean
        get() = runCatching { keyStore().containsAlias(KEY_ALIAS) }.getOrDefault(false)

    @Synchronized
    fun initialize(): Boolean = runCatching {
        val store = keyStore()
        if (!store.containsAlias(KEY_ALIAS)) {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            generator.init(spec)
            generator.generateKey()
        }
        vaultDirectory.mkdirs()
        true
    }.getOrDefault(false)

    /** Streams a selected media item into the app-private encrypted vault. */
    fun importEncryptedCopy(input: InputStream, safeFileName: String): File {
        check(initialize()) { "Could not initialize Android Keystore vault." }
        require(safeFileName.matches(Regex("[A-Za-z0-9._-]{1,100}"))) { "Unsafe vault filename." }
        val key = secretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(FILE_HEADER)
        // A fresh identifier prevents overwriting an earlier encrypted copy with the same name.
        val extension = safeFileName.substringAfterLast('.', "").takeIf { it.isNotBlank() }
        val baseName = if (extension == null) safeFileName else safeFileName.substringBeforeLast('.')
        val uniqueBase = "$baseName-${UUID.randomUUID().toString().take(8)}"
        val storedName = if (extension == null) "$uniqueBase.irisvault" else "$uniqueBase.$extension.irisvault"
        val outputFile = File(vaultDirectory, storedName)
        val temporaryEncrypted = File(vaultDirectory, ".${UUID.randomUUID()}.partial")
        try {
            temporaryEncrypted.outputStream().buffered().use { output ->
                output.write(FILE_HEADER)
                output.write(cipher.iv)
                CipherOutputStream(output, cipher).use { encrypted -> input.copyTo(encrypted) }
            }
            check(temporaryEncrypted.renameTo(outputFile)) { "Could not finalize the encrypted vault copy." }
            return outputFile
        } catch (error: Exception) {
            temporaryEncrypted.delete()
            outputFile.delete()
            throw error
        }
    }

    /**
     * Decrypts only to a caller-selected destination. GCM authentication is verified with doFinal
     * before any plaintext is copied to that destination. A private temporary file is removed on
     * both success and failure.
     */
    fun exportDecryptedCopy(encryptedFile: File, output: OutputStream) {
        require(encryptedFile.canonicalFile.parentFile == vaultDirectory.canonicalFile) {
            "Only files inside the IRIS private vault can be decrypted."
        }
        val temporaryPlaintext = File.createTempFile("iris-vault-export-", ".tmp", appContext.cacheDir)
        try {
            encryptedFile.inputStream().buffered().use { input ->
                val header = ByteArray(FILE_HEADER.size)
                readFully(input, header)
                check(header.contentEquals(FILE_HEADER)) { "Unsupported or damaged vault file." }
                val iv = ByteArray(GCM_IV_BYTES)
                readFully(input, iv)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
                cipher.updateAAD(FILE_HEADER)
                temporaryPlaintext.outputStream().buffered().use { staged ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        val plaintext = cipher.update(buffer, 0, count)
                        if (plaintext != null && plaintext.isNotEmpty()) staged.write(plaintext)
                    }
                    // Throws AEADBadTagException if the encrypted file has been tampered with.
                    val finalPlaintext = cipher.doFinal()
                    if (finalPlaintext.isNotEmpty()) staged.write(finalPlaintext)
                }
            }
            temporaryPlaintext.inputStream().buffered().use { verified -> verified.copyTo(output) }
            output.flush()
        } finally {
            temporaryPlaintext.delete()
        }
    }

    private fun readFully(input: InputStream, target: ByteArray) {
        var offset = 0
        while (offset < target.size) {
            val count = input.read(target, offset, target.size - offset)
            if (count < 0) error("Vault file is incomplete.")
            if (count > 0) offset += count
        }
    }

    fun listEncryptedItems(): List<File> = vaultDirectory.listFiles { file ->
        file.isFile && file.extension == "irisvault"
    }?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun deleteEncryptedItem(fileName: String): Boolean {
        if (!fileName.matches(Regex("[A-Za-z0-9._-]{1,180}\\.irisvault"))) return false
        val candidate = File(vaultDirectory, fileName)
        return runCatching {
            candidate.canonicalFile.parentFile == vaultDirectory.canonicalFile && candidate.isFile && candidate.delete()
        }.getOrDefault(false)
    }

    fun status(): String = if (isInitialized) {
        val keyProtection = runCatching {
            val key = secretKey()
            val keyInfo = KeyFactory.getInstance(key.algorithm, ANDROID_KEY_STORE)
                .getKeySpec(key, KeyInfo::class.java)
            if (keyInfo.isInsideSecureHardware) "hardware-backed" else "software-backed"
        }.getOrDefault("protection level unavailable")
        "Android Keystore AES-256-GCM key is ready · $keyProtection · ${listEncryptedItems().size} encrypted copies"
    } else {
        "Local encrypted vault is not initialized"
    }

    private fun secretKey(): SecretKey {
        val store = keyStore()
        return (store.getKey(KEY_ALIAS, null) as? SecretKey)
            ?: error("IRIS vault key is missing. Initialize the vault again.")
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }

    companion object {
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "com.iriscamera.app.private-media.aes256gcm.v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private val FILE_HEADER = byteArrayOf(0x49, 0x52, 0x49, 0x53, 0x56, 0x31, 0x00)
    }
}
