package com.acropin.owner.data.qr

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.spec.ECGenParameterSpec

internal class ApprovalDeviceKey private constructor(
    private val slug: String,
    private val key: PrivateKey,
    private val kid: String,
    val publicSpki: String
) {
    fun issue(issuedAt: Long): String = ApprovalToken.issue(slug, kid, key, issuedAt, ::base64Url)

    companion object {
        @Synchronized
        fun load(slug: String): ApprovalDeviceKey {
            require(slug.matches(Regex("[A-Za-z0-9_-]+"))) { "Set the restaurant menu slug first." }
            val digest = MessageDigest.getInstance("SHA-256")
            val alias = "acropin.approval." + base64Url(digest.digest(slug.toByteArray(Charsets.UTF_8)))
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (!store.containsAlias(alias)) {
                val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
                generator.initialize(
                    KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                        .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .build()
                )
                generator.generateKeyPair()
            }
            val spki = store.getCertificate(alias).publicKey.encoded
            val kid = base64Url(digest.digest(spki))
            return ApprovalDeviceKey(slug, store.getKey(alias, null) as PrivateKey, kid, Base64.encodeToString(spki, Base64.NO_WRAP))
        }
    }
}

private fun base64Url(bytes: ByteArray): String =
    Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
