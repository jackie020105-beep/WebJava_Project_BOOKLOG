<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.book.service.Yes24Client.BookDetail,booklog.book.service.Yes24Client.SearchBook" %>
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
    BookDetail detail = (BookDetail) request.getAttribute("bookDetail");
    String message = (String) request.getAttribute("bookDetailMessage");
    String returnQuery = (String) request.getAttribute("bookReturnQuery");
    String returnPath = returnQuery == null ? "" :
            "?q=" + escapeHtml(returnQuery) + "&amp;page=" + request.getAttribute("bookReturnPage");
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>공개 도서 상세 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <script defer src="${pageContext.request.contextPath}/assets/js/shelf-cover.js"></script>
    <style>
        .public-book { display: grid; grid-template-columns: minmax(100px, 160px) minmax(0, 1fr); gap: 24px; padding: 24px; border: 1px solid var(--border); border-radius: 8px; background: var(--surface); }
        .public-book h2 { margin-top: 0; overflow-wrap: anywhere; }
        .public-book-cover { width: 100%; }
        .public-book-placeholder { display: grid; place-items: center; color: var(--muted); border: 1px solid var(--border); border-radius: 8px; }
        .public-book dl { display: grid; grid-template-columns: auto 1fr; gap: 8px 18px; }
        .public-book dd { margin: 0; overflow-wrap: anywhere; }
        .book-introduction { white-space: pre-line; overflow-wrap: anywhere; }
        .book-actions { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
        .book-actions form { margin: 0; }
        @media (max-width: 540px) { .public-book { grid-template-columns: minmax(0, 1fr); } .public-book-cover { max-width: 140px; } }
    </style>
</head>
<body>
<header class="site-header">
    <div class="site-bar">
        <a class="brand" href="${pageContext.request.contextPath}/myLibrary.do">BOOKLOG</a>
        <nav class="site-nav" aria-label="주 메뉴">
            <a href="${pageContext.request.contextPath}/myLibrary.do">내 서재</a>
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
    <p class="intro"><a href="${pageContext.request.contextPath}/bookSearch.do<%= returnPath %>">도서 찾기로 돌아가기</a></p>
    <h1>공개 도서 상세</h1>
    <% if (request.getAttribute("yes24AddMessage") != null) { %>
    <p class="notice" role="status"><%= escapeHtml((String) request.getAttribute("yes24AddMessage")) %>
        <% if (Boolean.TRUE.equals(request.getAttribute("yes24AddCanViewShelf"))) { %>
        <a href="${pageContext.request.contextPath}/myLibrary.do">내 서재 보기</a>
        <% } %>
    </p>
    <% } %>
    <% if (detail == null) { %>
    <p class="error" role="alert"><%= escapeHtml(message) %></p>
    <% } else {
        SearchBook book = detail.book();
    %>
    <article class="public-book" aria-labelledby="public-book-title">
        <div class="shelf-cover public-book-cover">
            <% if (!book.coverUrl().isBlank()) { %>
            <img data-shelf-cover src="<%= escapeHtml(book.coverUrl()) %>" alt="" loading="lazy" referrerpolicy="no-referrer">
            <% } %>
            <span class="public-book-placeholder">표지 없음</span>
        </div>
        <section>
            <h2 id="public-book-title"><%= escapeHtml(book.title()) %></h2>
            <dl>
                <% if (!book.author().isBlank()) { %>
                <dt>저자</dt><dd><%= escapeHtml(book.author()) %></dd>
                <% } %>
                <% if (!book.publisher().isBlank()) { %>
                <dt>출판사</dt><dd><%= escapeHtml(book.publisher()) %></dd>
                <% } %>
                <% if (!detail.publishDate().isBlank()) { %>
                <dt>출간일</dt><dd><%= escapeHtml(detail.publishDate()) %></dd>
                <% } %>
                <% if (!detail.isbn13().isBlank()) { %>
                <dt>ISBN</dt><dd><%= escapeHtml(detail.isbn13()) %></dd>
                <% } %>
            </dl>
            <p>도서 정보 제공 · 예스24</p>
            <div class="book-actions">
                <% if (Boolean.TRUE.equals(request.getAttribute("alreadyOnShelf"))) { %>
                <a class="button" href="${pageContext.request.contextPath}/myLibrary.do">내 서재 보기</a>
                <% } else { %>
                <form method="post" action="${pageContext.request.contextPath}/yes24ShelfAdd.do">
                    <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                    <input type="hidden" name="itemId" value="<%= book.itemId() %>">
                    <input type="hidden" name="returnTo" value="detail">
                    <% if (returnQuery != null) { %>
                    <input type="hidden" name="q" value="<%= escapeHtml((String) request.getAttribute("bookReturnRawQuery")) %>">
                    <input type="hidden" name="page" value="${requestScope.bookReturnPage}">
                    <% } %>
                    <button class="button" type="submit">내 서재에 담기</button>
                </form>
                <% } %>
                <a class="button button-secondary" href="<%= escapeHtml(book.productUrl()) %>">YES24 상품 보기</a>
            </div>
            <% if (!detail.introduction().isBlank()) { %>
            <h3>책 소개</h3>
            <p class="book-introduction"><%= escapeHtml(detail.introduction()) %></p>
            <% } %>
        </section>
    </article>
    <jsp:include page="/WEB-INF/reading/publicFeedback.jsp" />
    <% if (Boolean.TRUE.equals(request.getAttribute("quotesForBook"))) { %>
    <jsp:include page="/WEB-INF/quote/cards.jsp" />
    <% } %>
    <% } %>
</main>
</body>
</html>
