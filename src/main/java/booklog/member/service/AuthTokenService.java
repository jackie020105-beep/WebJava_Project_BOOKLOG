package booklog.member.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import java.util.regex.Pattern;

import booklog.member.dao.AuthTokenDAO;
import booklog.member.vo.MemberSession;

public class AuthTokenService {
    public static final int REMEMBER_SECONDS = Math.toIntExact(Duration.ofDays(400).toSeconds());

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern COOKIE_FORMAT = Pattern.compile("([1-9][0-9]{0,18})\\.[A-Za-z0-9_-]{43}");

    private final AuthTokenDAO dao;

    public AuthTokenService(AuthTokenDAO dao) {
        this.dao = dao;
    }

    public Optional<String> issueRememberToken(MemberSession member) throws SQLException {
        String value = member.authVersion() + "." + newNonce();
        return dao.insertRememberToken(hashToken(value), member, REMEMBER_SECONDS)
                ? Optional.of(value) : Optional.empty();
    }

    public Optional<MemberSession> restore(String cookieValue) throws SQLException {
        if (cookieValue == null || cookieValue.length() > 63) {
            return Optional.empty();
        }
        var matcher = COOKIE_FORMAT.matcher(cookieValue);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        long version;
        try {
            version = Long.parseLong(matcher.group(1));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        return dao.findByRememberToken(hashToken(cookieValue), version);
    }

    public boolean isCurrent(MemberSession member) throws SQLException {
        return dao.isCurrent(member);
    }

    public void revokeLogin(MemberSession member) throws SQLException {
        dao.revokeLogin(member);
    }

    public static String newNonce() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] hashToken(String value) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable.", e);
        }
    }
}
