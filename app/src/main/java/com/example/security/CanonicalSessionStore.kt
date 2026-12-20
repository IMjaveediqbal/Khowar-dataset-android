package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.time.Instant
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.security.KeyStore

data class CanonicalSession(
    val firebaseUid: String,
    val accessToken: String,
    val accountId: String,
    val role: String,
    val expiresAt: Instant
)

class CanonicalSessionStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun save(session: CanonicalSession) {
        require(session.firebaseUid.isNotBlank())
        require(session.accessToken.isNotBlank())
        require(session.accountId.isNotBlank())
        val payload = JSONObject()
            .put("firebase_uid", session.firebaseUid)
            .put("access_token", session.accessToken)
            .put("account_id", session.accountId)
            .put("role", session.role)
            .put("expires_at", session.expiresAt.toString())
            .toString()
            .toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(payload)
        val envelope = JSONObject()
            .put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("ciphertext", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
        check(preferences.edit().putString(SESSION_KEY, envelope.toString()).commit()) {
            "Could not persist the canonical session securely."
        }
    }

    @Synchronized
    fun load(expectedFirebaseUid: String): CanonicalSession? {
        val encoded = preferences.getString(SESSION_KEY, null) ?: return null
        return try {
            val envelope = JSONObject(encoded)
            val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
            val ciphertext = Base64.decode(envelope.getString("ciphertext"), Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            val payload = JSONObject(String(cipher.doFinal(ciphertext), Charsets.UTF_8))
            val session = CanonicalSession(
                firebaseUid = payload.getString("firebase_uid"),
                accessToken = payload.getString("access_token"),
                accountId = payload.getString("account_id"),
                role = payload.getString("role"),
                expiresAt = Instant.parse(payload.getString("expires_at"))
            )
            if (session.firebaseUid != expectedFirebaseUid || !session.expiresAt.isAfter(Instant.now())) {
                clear()
                null
            } else {
                session
            }
        } catch (_: Exception) {
            // Keystore keys may be invalidated or unavailable after restore/device changes.
            clear()
            null
        }
    }

    @Synchronized
    fun clear() {
        preferences.edit().remove(SESSION_KEY).commit()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFERENCES_NAME = "kda_canonical_session"
        const val SESSION_KEY = "encrypted_session_v1"
        const val KEY_ALIAS = "kda_canonical_session_aes_v1"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
