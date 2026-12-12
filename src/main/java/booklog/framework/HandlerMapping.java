package booklog.framework;

import static java.util.Map.entry;

import java.util.Map;

import booklog.admin.AdminBooksController;
import booklog.admin.AdminFeaturedQuotesController;
import booklog.admin.AdminMembersController;
import booklog.admin.AdminModerationHistoryController;
import booklog.admin.AdminMonthlyReadingController;
import booklog.admin.AdminRequestsController;
import booklog.admin.ReportController;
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
import booklog.quote.QuoteController;
import booklog.quote.QuoteDAO;
import booklog.reading.ReadingContentController;
import booklog.reading.ReadingContentDAO;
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
        BookshelfDAO shelves = new BookshelfDAO();
        BookshelfService bookshelfService = new BookshelfService(shelves, yes24);
        ReadingContentController reading = new ReadingContentController(new ReadingContentDAO(shelves), authentication);
        BookshelfController bookshelf = new BookshelfController(bookshelfService, authentication, reading);
        QuoteController quotes = new QuoteController(new QuoteDAO(shelves), authentication, yes24);
        BookSearchController bookSearch = new BookSearchController(yes24, authentication, bookshelfService, reading, quotes);
        BookRequestController bookRequest = new BookRequestController(new BookRequestDAO(), authentication,
                bookshelfService, reading, quotes);
        MemberProfileController profile = new MemberProfileController(memberService, authentication);
        MemberWithdrawalController withdrawal = new MemberWithdrawalController(memberService, authentication);
        SuspendedWithdrawalController suspendedWithdrawal =
                new SuspendedWithdrawalController(memberService, authentication);
        AdminMembersController adminMembers = new AdminMembersController(authentication);
        AdminRequestsController adminRequests = new AdminRequestsController(authentication, shelves);
        AdminBooksController adminBooks = new AdminBooksController(authentication);
        ReportController reports = new ReportController(authentication, shelves);
        AdminModerationHistoryController moderationHistory = new AdminModerationHistoryController(authentication);
        AdminFeaturedQuotesController featured = new AdminFeaturedQuotesController(authentication);
        AdminMonthlyReadingController monthlyReading = new AdminMonthlyReadingController(authentication);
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
                entry("/readingNoteEdit.do", reading::noteForm),
                entry("/myReadingNote.do", reading::ownNote),
                entry("/publicReadingNote.do", reading::publicNote),
                entry("/publicReadingNotes.do", reading::publicReadingList),
                entry("/reviewEdit.do", reading::reviewForm),
                entry("/quotes.do", quotes::list),
                entry("/savedQuotes.do", quotes::saved),
                entry("/quoteRanking.do", quotes::ranking),
                entry("/featuredQuotes.do", quotes::featured),
                entry("/report.do", reports::form),
                entry("/quoteEdit.do", quotes::form),
                entry("/quoteDelete.do", quotes::confirmDelete),
                entry("/readingDelete.do", reading::confirmDelete),
                entry("/readingRoundStart.do", bookshelf::confirmStartRound),
                entry("/adminMembers.do", adminMembers::list),
                entry("/adminMember.do", adminMembers::detail),
                entry("/adminMemberConfirm.do", adminMembers::confirm),
                entry("/adminBookRequests.do", adminRequests::list),
                entry("/adminBookRequest.do", adminRequests::detail),
                entry("/adminBooks.do", adminBooks::list),
                entry("/adminBookEdit.do", adminBooks::edit),
                entry("/adminBookCover.do", adminBooks::cover),
                entry("/adminReports.do", reports::list),
                entry("/adminReport.do", reports::detail),
                entry("/adminModerationHistory.do", moderationHistory::list),
                entry("/adminFeaturedQuotes.do", featured::list),
                entry("/adminMonthlyReading.do", monthlyReading::list),
                entry("/myProfile.do", profile),
                entry("/myProfileEdit.do", profile::showEdit),
                entry("/withdrawal.do", withdrawal),
                entry("/suspendedWithdrawal.do", suspendedWithdrawal),
                entry("/suspendedWithdrawalConfirm.do", suspendedWithdrawal::confirm),
                entry("/signup.do", signup::showForm),
                entry("/signupCheckId.do", signup::checkLoginId));
        postMappings = Map.ofEntries(
                entry("/publicReadingNoteLike.do", reading::publicNoteLike),
                entry("/adminMonthlyReadingChange.do", monthlyReading::change),
                entry("/reportSubmit.do", reports::submit),
                entry("/adminReportProcess.do", reports::process),
                entry("/adminFeaturedQuoteSelect.do", featured::select),
                entry("/adminFeaturedQuoteCancel.do", featured::cancel),
                entry("/adminMemberChange.do", adminMembers::change),
                entry("/adminBookRequestDecide.do", adminRequests::decide),
                entry("/adminBookSave.do", adminBooks::save),
                entry("/loginProcess.do", login::login),
                entry("/logout.do", login::logout),
                entry("/myLibraryAdd.do", bookshelf::add),
                entry("/yes24ShelfAdd.do", bookSearch::addYes24Book),
                entry("/bookRequestCreate.do", bookRequest::submit),
                entry("/registeredBookShelfAdd.do", bookRequest::addRegisteredBook),
                entry("/myLibraryDeleteProcess.do", bookshelf::delete),
                entry("/readingRoundUpdate.do", bookshelf::updateRound),
                entry("/readingNoteSave.do", reading::saveNote),
                entry("/reviewSave.do", (request, response) -> reading.saveReview(request, response, bookshelf::detail)),
                entry("/readingDeleteProcess.do", reading::delete),
                entry("/quoteSave.do", quotes::save),
                entry("/quoteDeleteProcess.do", quotes::delete),
                entry("/quoteReaction.do", quotes::reaction),
                entry("/quoteOpen.do", quotes::open),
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
