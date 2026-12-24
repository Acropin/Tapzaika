package com.acropin.owner.data.qr;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.Signature;
import java.util.UUID;

/** Compact ES256 proof consumed by the customer scanner. All timestamps are Unix seconds. */
public final class ApprovalToken {
    private ApprovalToken() {}

    public interface UrlEncoder {
        String encode(byte[] bytes);
    }

    public static String issue(String slug, String kid, PrivateKey signingKey, long issuedAt,
                               UrlEncoder encoder) throws GeneralSecurityException {
        // Both identifiers go into JSON strings. The restaurant identifier is a URL slug.
        if (!slug.matches("[A-Za-z0-9_-]+") || !kid.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("A valid restaurant and device key are required.");
        }
        String header = "{\"alg\":\"ES256\",\"typ\":\"acropin-approval+jwt\",\"kid\":\"" + kid + "\"}";
        String claims = "{\"v\":1,\"aud\":\"customer-order-approval\",\"iss\":\"" + slug
                + "\",\"iat\":" + issuedAt + ",\"exp\":" + (issuedAt + 10)
                + ",\"jti\":\"" + UUID.randomUUID() + "\"}";
        String input = encoder.encode(header.getBytes(StandardCharsets.UTF_8)) + "."
                + encoder.encode(claims.getBytes(StandardCharsets.UTF_8));
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(signingKey);
        signer.update(input.getBytes(StandardCharsets.US_ASCII));
        return input + "." + encoder.encode(rawSignature(signer.sign()));
    }

    // Java's signer returns a DER SEQUENCE of two INTEGERs. ES256 uses two 32-byte magnitudes.
    private static byte[] rawSignature(byte[] der) throws GeneralSecurityException {
        if (der.length < 8 || der[0] != 0x30 || der[1] != der.length - 2) {
            throw new GeneralSecurityException("Invalid P-256 signature sequence");
        }
        byte[] raw = new byte[64];
        int pos = 2;
        for (int half = 0; half < 2; half++) {
            if (pos + 2 > der.length || der[pos++] != 2) {
                throw new GeneralSecurityException("Invalid signature integer");
            }
            int len = der[pos++] & 255;
            if (len < 1 || len > 33 || pos + len > der.length || der[pos] < 0) {
                throw new GeneralSecurityException("Invalid signature length");
            }
            if (len > 1 && der[pos] == 0) {
                pos++;
                len--;
            }
            if (len > 32) throw new GeneralSecurityException("Oversized signature integer");
            System.arraycopy(der, pos, raw, (half + 1) * 32 - len, len);
            pos += len;
        }
        if (pos != der.length) throw new GeneralSecurityException("Unexpected signature data");
        return raw;
    }
}
