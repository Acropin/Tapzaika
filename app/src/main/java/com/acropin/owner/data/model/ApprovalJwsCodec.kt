package com.acropin.owner.data.model

import org.json.JSONObject
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.security.spec.X509EncodedKeySpec

data class ApprovalJwsHeader(
    val alg: String,
    val typ: String,
    val kid: String
)

data class ApprovalJwsClaims(
    val v: Int,
    val aud: String,
    val iss: String,
    val iat: Long,
    val exp: Long,
    val jti: String,
    val orderId: String? = null,
    val table: String? = null,
    val staffId: String? = null,
    val staffRole: String? = null
)

data class ParsedApprovalJws(
    val rawToken: String,
    val headerB64u: String,
    val payloadB64u: String,
    val signatureB64u: String,
    val header: ApprovalJwsHeader,
    val claims: ApprovalJwsClaims,
    val rawSignatureBytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ParsedApprovalJws) return false
        return rawToken == other.rawToken &&
            header == other.header &&
            claims == other.claims &&
            rawSignatureBytes.contentEquals(other.rawSignatureBytes)
    }

    override fun hashCode(): Int {
        var result = rawToken.hashCode()
        result = 31 * result + header.hashCode()
        result = 31 * result + claims.hashCode()
        result = 31 * result + rawSignatureBytes.contentHashCode()
        return result
    }
}

sealed class ApprovalJwsVerificationResult {
    data class Valid(val parsed: ParsedApprovalJws) : ApprovalJwsVerificationResult()
    data class Invalid(val reason: String) : ApprovalJwsVerificationResult()
}

/**
 * Pure-Kotlin ES256 compact JWS parser, structural validator, and public-key verifier
 * matching the customer checkout approval scanner contract.
 *
 * Security invariant: This client codec NEVER holds or loads any EC private signing key.
 * Checkout codes are signed separately by ApprovalDeviceKey after owner registration.
 */
object ApprovalJwsCodec {

    const val EXPECTED_ALG = "ES256"
    const val EXPECTED_TYP = "acropin-approval+jwt"
    const val EXPECTED_AUD = "customer-order-approval"
    const val EXPECTED_VERSION = 1
    const val MAX_TTL_SECONDS = 30L
    const val DEFAULT_TTL_SECONDS = 20
    const val DEFAULT_ROTATION_INTERVAL_SECONDS = 15
    const val MIN_ROTATION_INTERVAL_SECONDS = 10
    const val MAX_ROTATION_INTERVAL_SECONDS = 15
    const val MAX_CLOCK_SKEW_SECONDS = 5L
    const val RAW_ES256_SIGNATURE_LENGTH = 64

    fun parseCompactJws(token: String): Result<ParsedApprovalJws> = runCatching {
        val trimmed = token.trim()
        require(trimmed.isNotEmpty()) { "Approval token cannot be blank." }
        val parts = trimmed.split('.')
        require(parts.size == 3) { "Approval JWS must have 3 compact Base64URL segments." }
        val (headerB64u, payloadB64u, signatureB64u) = parts
        require(headerB64u.isNotEmpty() && payloadB64u.isNotEmpty() && signatureB64u.isNotEmpty()) {
            "Approval JWS segments cannot be empty."
        }

        val headerJson = JSONObject(String(decodeBase64Url(headerB64u), StandardCharsets.UTF_8))
        val alg = headerJson.optString("alg", "")
        val typ = headerJson.optString("typ", "")
        val kid = headerJson.optString("kid", "").trim()
        require(alg == EXPECTED_ALG) { "Unsupported JWS alg '$alg' (expected $EXPECTED_ALG)." }
        require(typ == EXPECTED_TYP) { "Unsupported JWS typ '$typ' (expected $EXPECTED_TYP)." }
        require(kid.isNotEmpty()) { "Approval JWS header is missing kid." }

        val payloadJson = JSONObject(String(decodeBase64Url(payloadB64u), StandardCharsets.UTF_8))
        require(payloadJson.has("v") && !payloadJson.isNull("v")) { "Approval JWS missing version 'v'." }
        val version = payloadJson.getInt("v")
        val aud = payloadJson.optString("aud", "")
        val iss = payloadJson.optString("iss", "").trim()
        require(version == EXPECTED_VERSION) { "Unsupported approval JWS version $version." }
        require(aud == EXPECTED_AUD) { "Invalid approval JWS aud '$aud'." }
        require(iss.isNotEmpty()) { "Approval JWS missing issuer 'iss'." }

        require(payloadJson.has("iat") && payloadJson.has("exp")) { "Approval JWS missing iat/exp." }
        val iat = payloadJson.getLong("iat")
        val exp = payloadJson.getLong("exp")
        val ttl = exp - iat
        require(iat > 0L && ttl in 1L..MAX_TTL_SECONDS) {
            "Approval JWS lifetime (${ttl}s) must be between 1s and ${MAX_TTL_SECONDS}s."
        }

        val jti = payloadJson.optString("jti", "").trim()
        require(jti.isNotEmpty()) { "Approval JWS missing unique jti." }

        val orderId = payloadJson.optString("orderId", "").trim().takeIf { it.isNotEmpty() }
        val table = payloadJson.optString("table", "").trim().takeIf { it.isNotEmpty() }
        val staffId = payloadJson.optString("staffId", "").trim().takeIf { it.isNotEmpty() }
        val staffRole = payloadJson.optString("staffRole", "").trim().takeIf { it.isNotEmpty() }

        val rawSig = decodeBase64Url(signatureB64u)
        require(rawSig.size == RAW_ES256_SIGNATURE_LENGTH) {
            "ES256 signature must be raw 64-byte R||S format (got ${rawSig.size} bytes)."
        }

        ParsedApprovalJws(
            rawToken = trimmed,
            headerB64u = headerB64u,
            payloadB64u = payloadB64u,
            signatureB64u = signatureB64u,
            header = ApprovalJwsHeader(alg = alg, typ = typ, kid = kid),
            claims = ApprovalJwsClaims(
                v = version,
                aud = aud,
                iss = iss,
                iat = iat,
                exp = exp,
                jti = jti,
                orderId = orderId,
                table = table,
                staffId = staffId,
                staffRole = staffRole
            ),
            rawSignatureBytes = rawSig
        )
    }

    fun verifyEs256Jws(
        token: String,
        publicKeysByKid: Map<String, PublicKey>,
        expectedIssuer: String? = null,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
        maxClockSkewSeconds: Long = MAX_CLOCK_SKEW_SECONDS,
        consumedJtis: Set<String> = emptySet()
    ): ApprovalJwsVerificationResult {
        val parsed = parseCompactJws(token).getOrElse { err ->
            return ApprovalJwsVerificationResult.Invalid(err.message ?: "Malformed JWS")
        }

        if (!expectedIssuer.isNullOrBlank() &&
            !parsed.claims.iss.equals(expectedIssuer.trim(), ignoreCase = true)
        ) {
            return ApprovalJwsVerificationResult.Invalid(
                "Issuer mismatch: expected '$expectedIssuer' but got '${parsed.claims.iss}'."
            )
        }

        if (nowEpochSeconds + maxClockSkewSeconds < parsed.claims.iat) {
            return ApprovalJwsVerificationResult.Invalid("Approval token is not yet valid (iat in future).")
        }
        if (nowEpochSeconds - maxClockSkewSeconds > parsed.claims.exp) {
            return ApprovalJwsVerificationResult.Invalid("Approval token has expired.")
        }

        if (consumedJtis.contains(parsed.claims.jti)) {
            return ApprovalJwsVerificationResult.Invalid("Approval token jti has already been used.")
        }

        val publicKey = publicKeysByKid[parsed.header.kid]
            ?: return ApprovalJwsVerificationResult.Invalid("Unknown key id '${parsed.header.kid}'.")

        val verified = runCatching {
            val signingInput = "${parsed.headerB64u}.${parsed.payloadB64u}".toByteArray(StandardCharsets.US_ASCII)
            val derSignature = raw64ToDerSignature(parsed.rawSignatureBytes)
            Signature.getInstance("SHA256withECDSA").apply {
                initVerify(publicKey)
                update(signingInput)
            }.verify(derSignature)
        }.getOrDefault(false)

        return if (verified) {
            ApprovalJwsVerificationResult.Valid(parsed)
        } else {
            ApprovalJwsVerificationResult.Invalid("Invalid ES256 signature.")
        }
    }

    /**
     * Parses a public key from either SPKI PEM (`-----BEGIN PUBLIC KEY-----`) or JWK JSON (`kty=EC, crv=P-256`).
     * Explicitly refuses any JWK containing the private component `"d"`.
     */
    fun parsePublicKey(pemOrJwk: String): PublicKey {
        val trimmed = pemOrJwk.trim()
        require(trimmed.isNotEmpty()) { "Public key input cannot be blank." }
        if (trimmed.startsWith("{")) {
            val jwk = JSONObject(trimmed)
            require(!jwk.has("d")) { "Public JWK must not contain private field 'd'." }
            require(jwk.optString("kty") == "EC") { "JWK kty must be 'EC'." }
            require(jwk.optString("crv") == "P-256") { "JWK crv must be 'P-256'." }
            val xBytes = decodeBase64Url(jwk.getString("x"))
            val yBytes = decodeBase64Url(jwk.getString("y"))
            val point = ECPoint(BigInteger(1, xBytes), BigInteger(1, yBytes))
            val params = AlgorithmParameters.getInstance("EC").apply {
                init(ECGenParameterSpec("secp256r1"))
            }.getParameterSpec(ECParameterSpec::class.java)
            return KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(point, params))
        }

        val base64Body = trimmed
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace("\\s+".toRegex(), "")
        val spkiBytes = decodeBase64Standard(base64Body)
        return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(spkiBytes))
    }

    /**
     * Converts raw 64-byte IEEE P1363 ECDSA signature (R||S) into ASN.1 DER sequence expected by JCA SHA256withECDSA.
     */
    fun raw64ToDerSignature(raw64: ByteArray): ByteArray {
        require(raw64.size == RAW_ES256_SIGNATURE_LENGTH) {
            "Expected 64-byte raw ES256 signature, got ${raw64.size}."
        }
        val rDer = unsignedBigIntToDerInteger(raw64.copyOfRange(0, 32))
        val sDer = unsignedBigIntToDerInteger(raw64.copyOfRange(32, 64))
        val totalLen = rDer.size + sDer.size
        val out = ByteArray(2 + totalLen)
        out[0] = 0x30
        out[1] = totalLen.toByte()
        System.arraycopy(rDer, 0, out, 2, rDer.size)
        System.arraycopy(sDer, 0, out, 2 + rDer.size, sDer.size)
        return out
    }

    private fun unsignedBigIntToDerInteger(raw32: ByteArray): ByteArray {
        var offset = 0
        while (offset < raw32.size - 1 && raw32[offset] == 0.toByte()) {
            offset++
        }
        val needsLeadingZero = (raw32[offset].toInt() and 0x80) != 0
        val valueLen = raw32.size - offset + if (needsLeadingZero) 1 else 0
        val out = ByteArray(2 + valueLen)
        out[0] = 0x02
        out[1] = valueLen.toByte()
        var dest = 2
        if (needsLeadingZero) {
            out[dest++] = 0x00
        }
        System.arraycopy(raw32, offset, out, dest, raw32.size - offset)
        return out
    }

    fun encodeBase64Url(bytes: ByteArray): String {
        val table = BASE64_URL_ALPHABET
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i++].toInt() and 0xFF
            val hasB1 = i < bytes.size
            val b1 = if (hasB1) bytes[i++].toInt() and 0xFF else 0
            val hasB2 = i < bytes.size
            val b2 = if (hasB2) bytes[i++].toInt() and 0xFF else 0

            out.append(table[b0 ushr 2])
            out.append(table[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (hasB1) {
                out.append(table[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
            }
            if (hasB2) {
                out.append(table[b2 and 0x3F])
            }
        }
        return out.toString()
    }

    fun decodeBase64Url(input: String): ByteArray {
        require(!input.contains('=') && !input.contains('+') && !input.contains('/')) {
            "Invalid unpadded Base64URL string."
        }
        return decodeBase64WithLookup(input, urlSafe = true)
    }

    private fun decodeBase64Standard(input: String): ByteArray {
        val clean = input.trimEnd('=')
        return decodeBase64WithLookup(clean, urlSafe = false)
    }

    private fun decodeBase64WithLookup(input: String, urlSafe: Boolean): ByteArray {
        val rem = input.length % 4
        require(rem != 1) { "Invalid Base64 length." }
        val outputLen = (input.length / 4) * 3 + when (rem) {
            2 -> 1
            3 -> 2
            else -> 0
        }
        val out = ByteArray(outputLen)
        var outIdx = 0
        var i = 0
        while (i < input.length) {
            val c0 = decodeChar(input[i++], urlSafe)
            val c1 = decodeChar(input[i++], urlSafe)
            val c2 = if (i < input.length) decodeChar(input[i++], urlSafe) else -1
            val c3 = if (i < input.length) decodeChar(input[i++], urlSafe) else -1

            out[outIdx++] = ((c0 shl 2) or (c1 ushr 4)).toByte()
            if (c2 >= 0 && outIdx < outputLen) {
                out[outIdx++] = (((c1 and 0x0F) shl 4) or (c2 ushr 2)).toByte()
            }
            if (c3 >= 0 && outIdx < outputLen) {
                out[outIdx++] = (((c2 and 0x03) shl 6) or c3).toByte()
            }
        }
        return out
    }

    private fun decodeChar(ch: Char, urlSafe: Boolean): Int {
        return when (ch) {
            in 'A'..'Z' -> ch - 'A'
            in 'a'..'z' -> ch - 'a' + 26
            in '0'..'9' -> ch - '0' + 52
            '-' -> if (urlSafe) 62 else throw IllegalArgumentException("Unexpected '-' in standard Base64.")
            '_' -> if (urlSafe) 63 else throw IllegalArgumentException("Unexpected '_' in standard Base64.")
            '+' -> if (!urlSafe) 62 else throw IllegalArgumentException("Unexpected '+' in Base64URL.")
            '/' -> if (!urlSafe) 63 else throw IllegalArgumentException("Unexpected '/' in Base64URL.")
            else -> throw IllegalArgumentException("Invalid Base64 character '$ch'.")
        }
    }

    private val BASE64_URL_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_".toCharArray()
}
