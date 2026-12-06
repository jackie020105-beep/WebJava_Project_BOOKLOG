package booklog.framework;

import static java.util.Map.entry;

import java.util.Map;

import booklog.book.dao.BookRequestDAO;
import booklog.book.service.Yes24Client;
import booklog.controller.BookRequestController;
import booklog.controller.BookSearchController;
import booklog.controller.BookshelfController;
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
import booklog.shelf.dao.BookshelfDAO;
import booklog.shelf.service.BookshelfService;

public class HandlerMapping {
    private final Map<String, Controller> getMappings;
    private final Map<String, Controller> postMappings;

    public HandlerMapping() {
        MemberService memberService = new MemberServiceImpl(new MemberDAOImpl());
        SignupController signup = new SignupController(memberService);
        AuthTokenService authTokens = new AuthTokenService(new AuthTokenDAO());
        MemberAuthentication authentication = new MemberAuthentication(authTokens);
        LoginController login = new LoginController(memberService, authTokens, authentication);
        Yes24Client yes24 = new Yes24Client();
        BookshelfService bookshelfService = new BookshelfService(new BookshelfDAO(), yes24);
        BookshelfController bookshelf = new BookshelfController(bookshelfService, authentication);
        BookSearchController bookSearch = new BookSearchController(yes24, authentication, bookshelfService);
        BookRequestController bookRequest = new BookRequestController(new BookRequestDAO(), authentication, bookshelfService);
        MemberProfileController profile = new MemberProfileController(memberService, authentication);
        MemberWithdrawalController withdrawal = new MemberWithdrawalController(memberService, authentication);
        SuspendedWithdrawalController suspendedWithdrawal =
                new SuspendedWithdrawalController(memberService, authentication);
        getMappings = Map.ofEntries(
                entry("/login.do", login),
                entry("/loginSuccess.do", login::showSuccess),
                entry("/myLibrary.do", bookshelf),
                entry("/bookSearch.do", bookSearch),
                entry("/publicBook.do", bookSearch::detail),
                entry("/publicBookCover.do", bookRequest::publicCover),
                entry("/bookRequest.do", bookRequest::showForm),
                entry("/bookRequestCover.do", bookRequest::cover),
                entry("/myBookRequests.do", bookRequest::list),
                entry("/approvedRequestBook.do", bookRequest::approvedBook),
                entry("/registeredBook.do", bookRequest::registeredBook),
                entry("/myLibraryDetail.do", bookshelf::detail),
                entry("/myLibraryDelete.do", bookshelf::confirmDelete),
                entry("/readingRoundEdit.do", bookshelf::editRound),
                entry("/readingRoundStart.do", bookshelf::confirmStartRound),
                entry("/adminMembers.do", login::showAdminMembers),
                entry("/myProfile.do", profile),
                entry("/myProfileEdit.do", profile::showEdit),
                entry("/withdrawal.do", withdrawal),
                entry("/suspendedWithdrawal.do", suspendedWithdrawal),
                entry("/suspendedWithdrawalConfirm.do", suspendedWithdrawal::confirm),
                entry("/signup.do", signup::showForm),
                entry("/signupCheckId.do", signup::checkLoginId));
        postMappings = Map.ofEntries(
                entry("/loginProcess.do", login::login),
                entry("/logout.do", login::logout),
                entry("/myLibraryAdd.do", bookshelf::add),
                entry("/yes24ShelfAdd.do", bookSearch::addYes24Book),
                entry("/bookRequestCreate.do", bookRequest::submit),
                entry("/registeredBookShelfAdd.do", bookRequest::addRegisteredBook),
                entry("/myLibraryDeleteProcess.do", bookshelf::delete),
                entry("/readingRoundUpdate.do", bookshelf::updateRound),
                entry("/readingRoundCreate.do", bookshelf::createRound),
                entry("/myProfileUpdate.do", profile::update),
                entry("/withdrawalProcess.do", withdrawal::withdraw),
                entry("/suspendedWithdrawalVerify.do", suspendedWithdrawal::verify),
                entry("/suspendedWithdrawalProcess.do", suspendedWithdrawal::withdraw),
                entry("/suspendedWithdrawalCancel.do", suspendedWithdrawal::cancel),
                entry("/signupProcess.do", signup::register));
    }

    public Controller getController(String path) {
        return getMappings.get(path);
    }

    public Controller getPostController(String path) {
        return postMappings.get(path);
    }
}
