package com.example.drishtijava.face

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** App-private AES-GCM encrypted storage for names and face embeddings. */
class FaceProfileStore(context: Context) {
    private val file = AtomicFile(File(context.applicationContext.filesDir, FILE_NAME))
    private val lock = Any()

    @Throws(Exception::class)
    fun load(): List<FaceProfile> = synchronized(lock) {
        loadUnlocked()
    }

    @Throws(Exception::class)
    fun save(name: String?, references: List<FloatArray>?): FaceProfile {
        val cleanName = name?.trim().orEmpty()
        require(cleanName.isNotEmpty() && cleanName.length <= 40) {
            "Enter a name up to 40 characters"
        }
        require(references != null && references.size == 3) {
            "Three pose embeddings are required"
        }
        val normalized = references.map { reference ->
            val value = FaceMath.normalized(reference)
            require(value.isNotEmpty()) { "A face embedding was invalid" }
            value
        }
        val profile = FaceProfile(UUID.randomUUID().toString(), cleanName, normalized)
        synchronized(lock) {
            val profiles = loadUnlocked().toMutableList()
            val duplicate = profiles.any {
                it.name.trim().lowercase(Locale.ROOT) == cleanName.lowercase(Locale.ROOT)
            }
            require(!duplicate) { "A person with that name is already saved" }
            profiles.add(profile)
            writeEncrypted(encode(profiles))
        }
        return profile
    }

    @Throws(Exception::class)
    fun delete(profileId: String): Boolean = synchronized(lock) {
        val profiles = loadUnlocked().toMutableList()
        val removed = profiles.removeAll { it.id == profileId }
        if (removed) writeEncrypted(encode(profiles))
        removed
    }

    private fun loadUnlocked(): List<FaceProfile> {
        if (!file.baseFile.exists()) return emptyList()
        val packed = readAll(file)
        check(packed.size > IV_LENGTH) { "Encrypted profiles are incomplete" }
        val iv = packed.copyOfRange(0, IV_LENGTH)
        val encrypted = packed.copyOfRange(IV_LENGTH, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getExistingKey(), GCMParameterSpec(128, iv))
        val clear = cipher.doFinal(encrypted)
        return decode(String(clear, StandardCharsets.UTF_8))
    }

    private fun writeEncrypted(clearText: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(clearText.toByteArray(StandardCharsets.UTF_8))
        val packed = ByteArrayOutputStream(iv.size + encrypted.size).apply {
            write(iv)
            write(encrypted)
        }.toByteArray()

        var stream: FileOutputStream? = null
        try {
            stream = file.startWrite()
            stream.write(packed)
            file.finishWrite(stream)
        } catch (e: Exception) {
            if (stream != null) file.failWrite(stream)
            throw e
        }
    }

    companion object {
        const val FILE_NAME = "face-profiles.enc"
        private const val KEY_ALIAS = "drishti_face_profiles_v1"
        private const val IV_LENGTH = 12

        private fun getExistingKey(): SecretKey {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (!keyStore.containsAlias(KEY_ALIAS)) {
                throw GeneralSecurityException("Face profile encryption key is unavailable")
            }
            val saved = keyStore.getKey(KEY_ALIAS, null)
            return saved as? SecretKey
                ?: throw GeneralSecurityException("Face profile encryption key is invalid")
        }

        private fun getOrCreateKey(): SecretKey {
            try {
                return getExistingKey()
            } catch (missingKey: Exception) {
                val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                if (keyStore.containsAlias(KEY_ALIAS)) throw missingKey
            }
            val generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore"
            )
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            )
            return generator.generateKey()
        }

        private fun encode(profiles: List<FaceProfile>): String {
            val array = JSONArray()
            for (profile in profiles) {
                val embeddings = JSONArray()
                for (embedding in profile.getReferences()) {
                    val values = JSONArray()
                    for (value in embedding) values.put(value.toDouble())
                    embeddings.put(values)
                }
                val item = JSONObject()
                    .put("id", profile.id)
                    .put("name", profile.name)
                    .put("embeddings", embeddings)
                array.put(item)
            }
            return array.toString()
        }

        private fun decode(json: String): List<FaceProfile> {
            val array = JSONArray(json)
            return List(array.length()) { i ->
                val item = array.getJSONObject(i)
                val embeddings = item.getJSONArray("embeddings")
                val references = List(embeddings.length()) { j ->
                    val values = embeddings.getJSONArray(j)
                    FloatArray(values.length()) { k -> values.getDouble(k).toFloat() }
                }
                FaceProfile(item.getString("id"), item.getString("name"), references)
            }
        }

        private fun readAll(atomicFile: AtomicFile): ByteArray {
            atomicFile.openRead().use { input ->
                return input.readBytes()
            }
        }
    }
}
