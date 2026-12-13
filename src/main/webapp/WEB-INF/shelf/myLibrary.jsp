<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ taglib prefix="booklog" tagdir="/WEB-INF/tags" %>
<%@ page import="java.util.List,booklog.book.vo.Book,booklog.shelf.vo.ShelfEntry,booklog.shelf.service.BookshelfService.Search" %>
<%!
    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
%>
<%
    List<?> entries = (List<?>) request.getAttribute("shelfEntries");
    List<?> available = (List<?>) request.getAttribute("availableBooks");
    boolean loadFailed = Boolean.TRUE.equals(request.getAttribute("shelfLoadFailed"));
    boolean shelfEmpty = Boolean.TRUE.equals(request.getAttribute("shelfIsEmpty"));
    Search search = (Search) request.getAttribute("shelfSearch");
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>내 서재 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css?v=shelf-cover">
    <script defer src="${pageContext.request.contextPath}/assets/js/shelf-cover.js"></script>
    <style>
        .shelf-section { margin-top: 30px; }
        .shelf-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 220px), 1fr)); gap: 14px; padding: 0; list-style: none; }
        .shelf-card { display: flex; flex-direction: column; align-items: center; text-align: center; gap: 8px; padding: 20px; border: 1px solid var(--border); border-radius: 8px; background: var(--surface); overflow-wrap: anywhere; }
        .shelf-card h3 { margin: 0; }
        .shelf-card form { margin-top: auto; padding-top: 8px; }
        .shelf-book-details { color: var(--muted); }
        .shelf-round { color: var(--primary); font-weight: 700; }
        .shelf-search { display: grid; grid-template-columns: auto minmax(0, 1fr) auto auto auto; align-items: end; gap: 12px; margin-top: 24px; }
        .owned-books { grid-template-columns: repeat(4, minmax(0, 1fr)); }
        @media (max-width: 850px) { .owned-books { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
        @media (max-width: 640px) { .shelf-search { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
        @media (max-width: 420px) { .owned-books { grid-template-columns: minmax(0, 1fr); } }
    </style>
</head>
<body>
<header class="site-header">
    <div class="site-bar">
        <a class="brand" href="${pageContext.request.contextPath}/myLibrary.do">BOOKLOG</a>
        <nav class="site-nav" aria-label="주 메뉴">
            <a href="${pageContext.request.contextPath}/myLibrary.do" aria-current="page">내 서재</a>
            <a href="${pageContext.request.contextPath}/bookSearch.do">도서 찾기</a>
            <a href="${pageContext.request.contextPath}/publicReadingNotes.do">공개 독후감</a>
            <a href="${pageContext.request.contextPath}/quotes.do">글귀</a>
            <a href="${pageContext.request.contextPath}/savedQuotes.do">저장한 글귀</a>
            <a href="${pageContext.request.contextPath}/myProfile.do">내 정보</a>
            <form method="post" action="${pageContext.request.contextPath}/logout.do">
                <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                <button class="nav-button" type="submit">로그아웃</button>
            </form>
        </nav>
    </div>
</header>
<main class="page">
    <h1>내 서재</h1>
    <p class="notice" role="status" ${empty requestScope.shelfNotice ? 'hidden' : ''}>${requestScope.shelfNotice}</p>
    <p class="error" role="alert">${requestScope.shelfError}</p>
    <form class="shelf-search" method="get" action="${pageContext.request.contextPath}/myLibrary.do">
        <div class="field">
            <label for="shelf-field">검색 기준</label>
            <select class="control" id="shelf-field" name="field">
                <option value="TITLE" <%= search.byAuthor() ? "" : "selected" %>>제목</option>
                <option value="AUTHOR" <%= search.byAuthor() ? "selected" : "" %>>저자</option>
            </select>
        </div>
        <div class="field">
            <label for="shelf-keyword">검색어</label>
            <input class="control" type="search" id="shelf-keyword" name="keyword" value="<%= escapeHtml(search.keyword()) %>">
        </div>
        <div class="field">
            <label for="shelf-status">독서 상태</label>
            <select class="control" id="shelf-status" name="status">
                <option value="">전체</option>
                <option value="TO_READ" <%= "TO_READ".equals(search.status()) ? "selected" : "" %>>읽기 전</option>
                <option value="READING" <%= "READING".equals(search.status()) ? "selected" : "" %>>읽는 중</option>
                <option value="PAUSED" <%= "PAUSED".equals(search.status()) ? "selected" : "" %>>중지</option>
                <option value="COMPLETED" <%= "COMPLETED".equals(search.status()) ? "selected" : "" %>>완독</option>
            </select>
        </div>
        <div class="field">
            <label for="shelf-rating">내 별점</label>
            <select class="control" id="shelf-rating" name="rating">
                <option value="">전체</option>
                <% for (int score = 5; score >= 1; score--) { %>
                <option value="<%= score %>" <%= Integer.toString(score).equals(search.rating()) ? "selected" : "" %>><%= score %>점</option>
                <% } %>
                <option value="UNRATED" <%= "UNRATED".equals(search.rating()) ? "selected" : "" %>>별점 미등록</option>
            </select>
        </div>
        <button class="button" type="submit">검색</button>
    </form>
    <% if (!loadFailed) { %>
    <section class="shelf-section" aria-labelledby="my-books">
        <h2 id="my-books">내가 등록한 도서</h2>
        <% if (entries.isEmpty()) { %>
            <p><%= shelfEmpty ? "등록된 도서가 없습니다." : "검색 결과가 없습니다." %></p>
            <% if (shelfEmpty) { %>
                <a class="button" href="${pageContext.request.contextPath}/bookSearch.do">첫 도서 추가</a>
            <% } else { %>
                <a class="button button-secondary" href="${pageContext.request.contextPath}/myLibrary.do">조건 초기화</a>
            <% } %>
        <% } else { %>
        <ul class="shelf-grid owned-books">
            <% for (Object item : entries) {
                ShelfEntry entry = (ShelfEntry) item;
                Book book = entry.book();
            %>
            <li class="shelf-card">
                <booklog:shelfCover book="<%= book %>" contextPath="<%= request.getContextPath() %>" />
                <h3><a href="${pageContext.request.contextPath}/myLibraryDetail.do?shelfId=<%= entry.shelfId() %>"><%= escapeHtml(book.title()) %></a></h3>
                <% if (book.author() != null && !book.author().isBlank()) { %>
                <p class="shelf-book-details"><%= escapeHtml(book.author()) %></p>
                <% } %>
                <% if (book.yes24ItemId() != null) { %>
                <p class="shelf-book-details">도서 정보 제공 · <a href="https://www.yes24.com/product/goods/<%= escapeHtml(book.yes24ItemId()) %>">예스24</a></p>
                <% } %>
                <p class="shelf-round"><%= entry.roundNo() > 0 ? entry.roundNo() + "회독 · " : "" %><%= entry.statusLabel() %></p>
                <p><%= entry.score() == null ? "별점 미등록" : "내 별점 " + entry.score() + "점" %></p>
            </li>
            <% } %>
        </ul>
        <% } %>
    </section>
    <section class="shelf-section" aria-labelledby="available-books">
        <h2 id="available-books">최근 등록된 도서</h2>
        <% if (available.isEmpty()) { %>
            <p>새로 담을 도서가 없습니다.</p>
        <% } else { %>
        <ul class="shelf-grid">
            <% for (Object item : available) {
                Book book = (Book) item;
            %>
            <li class="shelf-card">
                <booklog:shelfCover book="<%= book %>" contextPath="<%= request.getContextPath() %>" />
                <h3><%= escapeHtml(book.title()) %></h3>
                <p class="shelf-book-details">
                    <%= escapeHtml(book.author()) %><%= book.publisher() == null ? "" : " · " + escapeHtml(book.publisher()) %>
                </p>
                <form method="post" action="${pageContext.request.contextPath}/myLibraryAdd.do">
                    <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                    <input type="hidden" name="bookId" value="<%= book.bookId() %>">
                    <button class="button" type="submit">내 서재에 담기</button>
                </form>
            </li>
            <% } %>
        </ul>
        <% } %>
    </section>
    <% } %>
</main>
<footer class="site-footer"><p>BOOKLOG · 책과 생각이 쌓이는 곳</p></footer>
</body>
</html>
