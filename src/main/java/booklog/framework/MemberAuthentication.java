package booklog.framework;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.SQLException;
import java.util.Optional;

import booklog.member.service.AuthTokenService;
import booklog.member.vo.MemberSession;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class MemberAuthentication {
    public static final String MEMBER = "member";
    public static final String CSRF_TOKEN = "csrfToken";
    private static final String REMEMBER_COOKIE = "BOOKLOG_REMEMBER";

    private final AuthTokenService authTokens;

    public MemberAuthentication(AuthTokenService authTokens) {
        this.authTokens = authTokens;
    }

    public Optional<MemberSession> currentMember(HttpServletRequest request, HttpServletResponse response)
            throws SQLException {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(MEMBER) instanceof MemberSession member) {
            if (authTokens.isCurrent(member)) {
                return Optional.of(member);
            }
            session.invalidate();
        }

        String value = readRememberCookie(request);
        if (value == null) {
            return Optional.empty();
        }
        Optional<MemberSession> restored = authTokens.restore(value);
        if (restored.isPresent()) {
            startSession(request, restored.get());
        } else {
            setRememberCookie(request, response, "", 0);
        }
        return restored;
    }

    public static void startSession(HttpServletRequest request, MemberSession member) {
        HttpSession previous = request.getSession(false);
        if (previous != null) {
            previous.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setMaxInactiveInterval(0);
        session.setAttribute(MEMBER, member);
        session.setAttribute(CSRF_TOKEN, AuthTokenService.newNonce());
    }

    public static void exposeCsrf(HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        synchronized (session) {
            Object token = session.getAttribute(CSRF_TOKEN);
            if (token == null) {
                token = AuthTokenService.newNonce();
                session.setAttribute(CSRF_TOKEN, token);
            }
            request.setAttribute(CSRF_TOKEN, token);
        }
    }

    public static boolean validCsrf(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        String token = request.getParameter(CSRF_TOKEN);
        return session != null && session.getAttribute(CSRF_TOKEN) instanceof String expected
                && token != null && token.length() == expected.length()
                && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                        token.getBytes(StandardCharsets.UTF_8));
    }

    private static String readRememberCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (REMEMBER_COOKIE.equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }

    public static void setRememberCookie(HttpServletRequest request, HttpServletResponse response,
                                         String value, int maxAge) {
        Cookie cookie = new Cookie(REMEMBER_COOKIE, value);
        String path = request.getContextPath();
        cookie.setPath(path.isEmpty() ? "/" : path);
        cookie.setMaxAge(maxAge);
        cookie.setHttpOnly(true);
        cookie.setSecure(request.isSecure());
        cookie.setAttribute("SameSite", "Lax");
        response.addCookie(cookie);
    }
}
