package booklog.util;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PasswordHasher {
    private static final String FORMAT = "pbkdf2-sha256";
    private static final int MIN_ITERATIONS = 600_000;
    private static final int ITERATIONS = 600_000;
    private static final int MAX_ITERATIONS = 2_000_000;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {
    }

    public static String hash(String password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);

        byte[] hash = derive(password, salt, ITERATIONS);
        Base64.Encoder encoder = Base64.getEncoder();
        return FORMAT + "$" + ITERATIONS + "$"
                + encoder.encodeToString(salt) + "$"
                + encoder.encodeToString(hash);
    }

    public static boolean matches(String password, String storedHash) {
        if (password == null || storedHash == null || storedHash.length() > 255) {
            return false;
        }

        String[] fields = storedHash.split("\\$", -1);
        if (fields.length != 4 || !FORMAT.equals(fields[0])) {
            return false;
        }

        int iterations;
        byte[] salt;
        byte[] expected;
        try {
            iterations = Integer.parseInt(fields[1]);
            Base64.Decoder decoder = Base64.getDecoder();
            salt = decoder.decode(fields[2]);
            expected = decoder.decode(fields[3]);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS
                || salt.length != SALT_BYTES || expected.length != HASH_BITS / Byte.SIZE) {
            return false;
        }

        return MessageDigest.isEqual(expected, derive(password, salt, iterations));
    }

    private static byte[] derive(String password, byte[] salt, int iterations) {
        char[] characters = password.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(characters, salt, iterations, HASH_BITS);
        Arrays.fill(characters, '\0');

        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing failed.", e);
        } finally {
            spec.clearPassword();
        }
    }
}
