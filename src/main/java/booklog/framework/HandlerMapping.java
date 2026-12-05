package booklog.framework;

import static java.util.Map.entry;

import java.util.Map;

import booklog.controller.Controller;
import booklog.controller.LoginController;
import booklog.controller.MemberProfileController;
import booklog.controller.MemberWithdrawalController;
import booklog.controller.SignupController;
import booklog.controller.SuspendedWithdrawalController;
import booklog.member.dao.AuthTokenDAO;
import booklog.member.dao.MemberDAOImpl;
import booklog.member.service.AuthTokenService;
import booklog.member.service.MemberService;
import booklog.member.service.MemberServiceImpl;

public class HandlerMapping {
    private final Map<String, Controller> getMappings;
    private final Map<String, Controller> postMappings;

    public HandlerMapping() {
        MemberService memberService = new MemberServiceImpl(new MemberDAOImpl());
        SignupController signup = new SignupController(memberService);
        AuthTokenService authTokens = new AuthTokenService(new AuthTokenDAO());
        MemberAuthentication authentication = new MemberAuthentication(authTokens);
        LoginController login = new LoginController(memberService, authTokens, authentication);
        MemberProfileController profile = new MemberProfileController(memberService, authentication);
        MemberWithdrawalController withdrawal = new MemberWithdrawalController(memberService, authentication);
        SuspendedWithdrawalController suspendedWithdrawal =
                new SuspendedWithdrawalController(memberService, authentication);
        getMappings = Map.ofEntries(
                entry("/login.do", login),
                entry("/loginSuccess.do", login::showSuccess),
                entry("/myLibrary.do", login::showLibrary),
                entry("/adminMembers.do", login::showAdminMembers),
                entry("/myProfile.do", profile),
                entry("/myProfileEdit.do", profile::showEdit),
                entry("/withdrawal.do", withdrawal),
                entry("/suspendedWithdrawal.do", suspendedWithdrawal),
                entry("/suspendedWithdrawalConfirm.do", suspendedWithdrawal::confirm),
                entry("/signup.do", signup::showForm),
                entry("/signupCheckId.do", signup::checkLoginId));
        postMappings = Map.of(
                "/loginProcess.do", login::login,
                "/logout.do", login::logout,
                "/myProfileUpdate.do", profile::update,
                "/withdrawalProcess.do", withdrawal::withdraw,
                "/suspendedWithdrawalVerify.do", suspendedWithdrawal::verify,
                "/suspendedWithdrawalProcess.do", suspendedWithdrawal::withdraw,
                "/suspendedWithdrawalCancel.do", suspendedWithdrawal::cancel,
                "/signupProcess.do", signup::register);
    }

    public Controller getController(String path) {
        return getMappings.get(path);
    }

    public Controller getPostController(String path) {
        return postMappings.get(path);
    }
}
