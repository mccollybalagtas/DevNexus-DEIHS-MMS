package com.deihs.mms.util;

import org.mindrot.jbcrypt.BCrypt;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Minimal TOTP (RFC 6238) + recovery-code helpers for local 2FA.
 * No external OTP dependency: uses HMAC-SHA1 and Base32.
 */
public final class TwoFactorAuth {

    public static final int CODE_DIGITS = 6;
    public static final int PERIOD_SECONDS = 30;
    public static final int SECRET_BYTES = 20; // 160-bit secret
    public static final int RECOVERY_CODE_COUNT = 10;

    private static final char[] BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    private TwoFactorAuth() {}

    public static String generateSecret() {
        byte[] bytes = new byte[SECRET_BYTES];
        RANDOM.nextBytes(bytes);
        return base32Encode(bytes);
    }

    public static String otpAuthUri(String issuer, String accountName, String secret) {
        String label = urlEncode(issuer) + ":" + urlEncode(accountName);
        return "otpauth://totp/" + label
                + "?secret=" + secret
                + "&issuer=" + urlEncode(issuer)
                + "&algorithm=SHA1&digits=" + CODE_DIGITS
                + "&period=" + PERIOD_SECONDS;
    }

    /** Verifies a 6-digit TOTP code, allowing +/- 1 time step for clock skew. */
    public static boolean verifyTotp(String base32Secret, String code) {
        if (base32Secret == null || code == null) return false;
        String normalized = code.trim().replaceAll("[\\s-]", "");
        if (!normalized.matches("\\d{" + CODE_DIGITS + "}")) return false;
        byte[] secret;
        try {
            secret = base32Decode(base32Secret);
        } catch (IllegalArgumentException e) {
            return false;
        }
        long now = System.currentTimeMillis() / 1000L / PERIOD_SECONDS;
        for (long offset = -1; offset <= 1; offset++) {
            if (constantTimeEquals(normalized, totp(secret, now + offset))) {
                return true;
            }
        }
        return false;
    }

    public static List<String> generateRecoveryCodes() {
        List<String> codes = new ArrayList<>(RECOVERY_CODE_COUNT);
        for (int i = 0; i < RECOVERY_CODE_COUNT; i++) {
            codes.add(randomRecoveryCode());
        }
        return codes;
    }

    /** Stores one BCrypt hash per line. */
    public static String hashRecoveryCodes(List<String> codes) {
        StringBuilder sb = new StringBuilder();
        for (String code : codes) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(BCrypt.hashpw(normalizeRecoveryCode(code), BCrypt.gensalt(10)));
        }
        return sb.toString();
    }

    /**
     * Checks a recovery code against stored hashes. Returns the updated hash
     * blob with the used code removed, or null if no code matched.
     */
    public static String consumeRecoveryCode(String storedHashes, String candidate) {
        if (storedHashes == null || storedHashes.isBlank() || candidate == null || candidate.isBlank()) {
            return null;
        }
        String normalized = normalizeRecoveryCode(candidate);
        String[] lines = storedHashes.split("\\R+");
        List<String> remaining = new ArrayList<>(lines.length);
        boolean matched = false;
        for (String line : lines) {
            String hash = line.trim();
            if (hash.isEmpty()) continue;
            if (!matched && BCrypt.checkpw(normalized, hash)) {
                matched = true; // consume this one
            } else {
                remaining.add(hash);
            }
        }
        if (!matched) return null;
        return String.join("\n", remaining);
    }

    public static String normalizeRecoveryCode(String code) {
        return code == null ? "" : code.trim().replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
    }

    public static String prettyRecoveryCode(String code) {
        String n = normalizeRecoveryCode(code);
        if (n.length() == 8) return n.substring(0, 4) + "-" + n.substring(4);
        return n;
    }

    static String totp(byte[] secret, long counter) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secret, "HmacSHA1"));
            byte[] msg = ByteBuffer.allocate(8).putLong(counter).array();
            byte[] hash = mac.doFinal(msg);
            int offset = hash[hash.length - 1] & 0x0f;
            int binary = ((hash[offset] & 0x7f) << 24)
                    | ((hash[offset + 1] & 0xff) << 16)
                    | ((hash[offset + 2] & 0xff) << 8)
                    | (hash[offset + 3] & 0xff);
            int otp = binary % (int) Math.pow(10, CODE_DIGITS);
            return String.format("%0" + CODE_DIGITS + "d", otp);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("TOTP unavailable: " + e.getMessage(), e);
        }
    }

    static String base32Encode(byte[] data) {
        StringBuilder out = new StringBuilder((data.length * 8 + 4) / 5);
        int buffer = 0;
        int bitsLeft = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xff);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                out.append(BASE32_ALPHABET[(buffer >> (bitsLeft - 5)) & 0x1f]);
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            out.append(BASE32_ALPHABET[(buffer << (5 - bitsLeft)) & 0x1f]);
        }
        return out.toString();
    }

    static byte[] base32Decode(String value) {
        String s = value.trim().replace("=", "").replace(" ", "").toUpperCase(Locale.ROOT);
        List<Byte> bytes = new ArrayList<>(s.length() * 5 / 8);
        int buffer = 0;
        int bitsLeft = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int val = base32Value(c);
            if (val < 0) throw new IllegalArgumentException("Invalid base32 character: " + c);
            buffer = (buffer << 5) | val;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                bytes.add((byte) ((buffer >> (bitsLeft - 8)) & 0xff));
                bitsLeft -= 8;
            }
        }
        byte[] out = new byte[bytes.size()];
        for (int i = 0; i < bytes.size(); i++) out[i] = bytes.get(i);
        return out;
    }

    private static int base32Value(char c) {
        if (c >= 'A' && c <= 'Z') return c - 'A';
        if (c >= '2' && c <= '7') return 26 + (c - '2');
        return -1;
    }

    private static String randomRecoveryCode() {
        // 8 chars, Crockford-ish readable alphabet (no ambiguous 0/O/1/I).
        final char[] alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
        char[] out = new char[8];
        for (int i = 0; i < out.length; i++) {
            out[i] = alphabet[RANDOM.nextInt(alphabet.length)];
        }
        return new String(out);
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) return false;
        int r = 0;
        for (int i = 0; i < a.length(); i++) r |= a.charAt(i) ^ b.charAt(i);
        return r == 0;
    }

    private static String urlEncode(String s) {
        // Minimal percent-encoding for otpauth URI components.
        StringBuilder out = new StringBuilder();
        for (byte b : s.getBytes(java.nio.charset.StandardCharsets.UTF_8)) {
            int c = b & 0xff;
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '_' || c == '.' || c == '~') {
                out.append((char) c);
            } else if (c == ' ') {
                out.append("%20");
            } else {
                out.append(String.format("%%%02X", c));
            }
        }
        return out.toString();
    }
}
