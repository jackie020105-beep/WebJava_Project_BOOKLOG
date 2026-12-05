package booklog.controller;

import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import booklog.framework.MemberAuthentication;
import booklog.member.service.MemberService;
import booklog.member.vo.MemberSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class SuspendedWithdrawalController implements Controller {
    private static final String ENTRY = "/suspendedWithdrawal.do";
    private static final String CONFIRM = "/suspendedWithdrawalConfirm.do";
    private static final String VERIFICATION_VIEW = "/WEB-INF/member/suspendedWithdrawalVerify.jsp";
    private static final String CONFIRMATION_VIEW = "/WEB-INF/member/withdrawalConfirm.jsp";
    private static final String VERIFICATION = "suspendedWithdrawalVerification";
    private static final Duration VERIFICATION_LIFETIME = Duration.ofMinutes(5);

    private final MemberService memberService;
    private final MemberAuthentication authentication;
    private final Clock clock;

    public SuspendedWithdrawalController(MemberService memberService, MemberAuthentication authentication) {
        this(memberService, authentication, Clock.systemUTC());
    }

    SuspendedWithdrawalController(MemberService memberService, MemberAuthentication authentication,
                                  Clock clock) {
        this.memberService = memberService;
        this.authentication = authentication;
        this.clock = clock;
    }

    @Override
    public String handleRequest(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        try {
            return allowVerification(request, response) ? verificationForm(request) : null;
        } catch (SQLException e) {
            return databaseError(request, response, e);
        }
    }

    public String verify(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        try {
            if (!allowVerification(request, response)) {
                return null;
            }
            if (!MemberAuthentication.validCsrf(request)) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                request.setAttribute("verificationError", "확인 화면이 만료되었습니다. 다시 입력해 주세요.");
                return verificationForm(request);
            }

            HttpSession previous = request.getSession(false);
            if (previous != null) {
                previous.removeAttribute(VERIFICATION);
            }
            Optional<MemberSession> member = memberService.verifySuspendedWithdrawal(
                    request.getParameter("loginId"), request.getParameter("currentPassword"));
            if (member.isEmpty()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                request.setAttribute("verificationError", "아이디, 비밀번호 또는 계정 상태를 확인해 주세요.");
                return verificationForm(request);
            }

            if (previous != null) {
                previous.invalidate();
            }
            request.getSession(true).setAttribute(VERIFICATION,
                    new Verification(member.get(), clock.instant().plus(VERIFICATION_LIFETIME)));
            MemberAuthentication.setRememberCookie(request, response, "", 0);
            redirect(request, response, CONFIRM);
            return null;
        } catch (SQLException e) {
            return databaseError(request, response, e);
        }
    }

    public String confirm(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        try {
            if (!allowVerification(request, response)) {
                return null;
            }
            if (readVerification(request, false).isEmpty()) {
                redirect(request, response, ENTRY);
                return null;
            }
            MemberAuthentication.exposeCsrf(request);
            request.setAttribute("suspendedWithdrawal", Boolean.TRUE);
            return CONFIRMATION_VIEW;
        } catch (SQLException e) {
            return databaseError(request, response, e);
        }
    }

    public String withdraw(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        try {
            if (!allowVerification(request, response)) {
                return null;
            }
            if (!MemberAuthentication.validCsrf(request)) {
                redirect(request, response, ENTRY);
                return null;
            }
            Optional<MemberSession> member = readVerification(request, true);
            if (member.isEmpty() || !memberService.withdrawVerifiedSuspendedAccount(member.get())) {
                redirect(request, response, ENTRY);
                return null;
            }

            MemberWithdrawalController.completeWithdrawal(request, response);
            return null;
        } catch (SQLException e) {
            return databaseError(request, response, e);
        }
    }

    public String cancel(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.setHeader("Cache-Control", "no-store");
        if (MemberAuthentication.validCsrf(request)) {
            readVerification(request, true);
        }
        redirect(request, response, ENTRY);
        return null;
    }

    private boolean allowVerification(HttpServletRequest request, HttpServletResponse response)
            throws IOException, SQLException {
        response.setHeader("Cache-Control", "no-store");
        if (authentication.currentMember(request, response).isEmpty()) {
            return true;
        }
        redirect(request, response, "/loginSuccess.do");
        return false;
    }

    private Optional<MemberSession> readVerification(HttpServletRequest request, boolean consume) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return Optional.empty();
        }
        synchronized (session) {
            if (!(session.getAttribute(VERIFICATION) instanceof Verification verification)) {
                return Optional.empty();
            }
            boolean current = clock.instant().isBefore(verification.expiresAt());
            if (!current || consume) {
                session.removeAttribute(VERIFICATION);
            }
            return current ? Optional.of(verification.member()) : Optional.empty();
        }
    }

    private static String verificationForm(HttpServletRequest request) {
        MemberAuthentication.exposeCsrf(request);
        return VERIFICATION_VIEW;
    }

    private static String databaseError(HttpServletRequest request, HttpServletResponse response,
                                        SQLException error) throws IOException {
        request.getServletContext().log("BOOKLOG suspended withdrawal SQL error: " + error.getErrorCode());
        response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        return null;
    }

    private static void redirect(HttpServletRequest request, HttpServletResponse response, String location)
            throws IOException {
        response.sendRedirect(request.getContextPath() + location, HttpServletResponse.SC_SEE_OTHER);
    }

    private record Verification(MemberSession member, Instant expiresAt) {
    }
}
