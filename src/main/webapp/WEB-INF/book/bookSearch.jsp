<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.book.service.Yes24Client.SearchBook,booklog.book.service.Yes24Client.SearchResult,java.net.URLEncoder,java.nio.charset.StandardCharsets" %>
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
    String query = (String) request.getAttribute("searchQuery");
    String message = (String) request.getAttribute("searchMessage");
    SearchResult result = (SearchResult) request.getAttribute("searchResult");
    String queryParam = query == null ? "" : URLEncoder.encode(query, StandardCharsets.UTF_8);
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>도서 찾기 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <script defer src="${pageContext.request.contextPath}/assets/js/shelf-cover.js"></script>
    <style>
        .book-search-form, .search-pages { display: flex; align-items: end; gap: 12px; flex-wrap: wrap; }
        .book-search-form .field { flex: 1 1 200px; margin: 0; }
        .search-results { display: grid; gap: 12px; padding: 0; list-style: none; }
        .search-book { display: grid; grid-template-columns: 72px minmax(0, 1fr); gap: 16px; align-items: start; padding: 16px; border: 1px solid var(--border); border-radius: 8px; background: var(--surface); }
        .search-book h3 { margin: 0 0 8px; overflow-wrap: anywhere; }
        .search-book p { margin: 0 0 8px; overflow-wrap: anywhere; }
        .search-book-cover { width: 72px; height: 106px; object-fit: contain; background: var(--surface); }
        .search-book-placeholder { display: grid; place-items: center; font-size: 12px; color: var(--muted); }
        .search-pages { align-items: center; margin-top: 20px; }
        .book-actions { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
        .book-actions form { margin: 0; }
    </style>
</head>
<body>
<header class="site-header">
    <div class="site-bar">
        <a class="brand" href="${pageContext.request.contextPath}/myLibrary.do">BOOKLOG</a>
        <nav class="site-nav" aria-label="주 메뉴">
            <a href="${pageContext.request.contextPath}/myLibrary.do">내 서재</a>
            <a href="${pageContext.request.contextPath}/bookSearch.do" aria-current="page">도서 찾기</a>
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
    <h1>도서 찾기</h1>
    <form class="book-search-form" method="get" action="${pageContext.request.contextPath}/bookSearch.do">
        <div class="field">
            <label for="book-query">검색어</label>
            <input class="control" type="search" id="book-query" name="q" maxlength="100"
                   value="<%= escapeHtml(query) %>" placeholder="도서명을 입력해 주세요" required>
        </div>
        <button class="button" type="submit">YES24 검색</button>
    </form>
    <div class="actions">
        <a class="button button-secondary" href="${pageContext.request.contextPath}/bookRequest.do">없는 책 등록 요청</a>
        <a class="button button-secondary" href="${pageContext.request.contextPath}/myBookRequests.do">내 도서 등록 요청</a>
    </div>
    <% if (request.getAttribute("yes24AddMessage") != null) { %>
    <p class="notice" role="status"><%= escapeHtml((String) request.getAttribute("yes24AddMessage")) %>
        <% if (Boolean.TRUE.equals(request.getAttribute("yes24AddCanViewShelf"))) { %>
        <a href="${pageContext.request.contextPath}/myLibrary.do">내 서재 보기</a>
        <% } %>
    </p>
    <% } %>
    <% if (message != null) { %>
    <p class="error" role="alert"><%= escapeHtml(message) %></p>
    <% } else if (result != null && result.items().isEmpty()) { %>
    <p class="notice" role="status">검색 결과가 없습니다.</p>
    <% } else if (result != null) { %>
    <section aria-labelledby="search-result-title">
        <h2 id="search-result-title">검색 결과</h2>
        <p>도서 정보 제공 · 예스24</p>
        <ul class="search-results">
            <% for (SearchBook book : result.items()) { %>
            <li class="search-book">
                <div class="shelf-cover search-book-cover">
                    <% if (!book.coverUrl().isEmpty()) { %>
                    <img data-shelf-cover src="<%= escapeHtml(book.coverUrl()) %>" alt="" loading="lazy" referrerpolicy="no-referrer">
                    <% } %>
                    <span class="search-book-placeholder">표지 없음</span>
                </div>
                <div>
                    <h3><%= escapeHtml(book.title()) %></h3>
                    <p><%= escapeHtml(book.author()) %><%= book.publisher().isBlank() ? "" : " · " + escapeHtml(book.publisher()) %></p>
                    <div class="book-actions">
                        <a class="button button-secondary" href="${pageContext.request.contextPath}/publicBook.do?itemId=<%= book.itemId() %>&amp;q=<%= escapeHtml(queryParam) %>&amp;page=<%= result.page() %>">공개 도서 보기</a>
                        <form method="post" action="${pageContext.request.contextPath}/yes24ShelfAdd.do">
                            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                            <input type="hidden" name="itemId" value="<%= book.itemId() %>">
                            <input type="hidden" name="returnTo" value="search">
                            <input type="hidden" name="q" value="<%= escapeHtml(query) %>">
                            <input type="hidden" name="page" value="<%= result.page() %>">
                            <button class="button" type="submit" aria-label="<%= escapeHtml(book.title()) %> 내 서재에 담기">내 서재에 담기</button>
                        </form>
                        <a href="<%= escapeHtml(book.productUrl()) %>">YES24 상품 보기</a>
                    </div>
                </div>
            </li>
            <% } %>
        </ul>
        <% if (result.page() > 1 || result.hasNextPage()) { %>
        <form class="search-pages" method="get" action="${pageContext.request.contextPath}/bookSearch.do" aria-label="검색 결과 페이지">
            <input type="hidden" name="q" value="<%= escapeHtml(query) %>">
            <% if (result.page() > 1) { %>
            <button class="button button-secondary" type="submit" name="page" value="<%= result.page() - 1 %>">이전</button>
            <% } %>
            <span><%= result.page() %> 페이지</span>
            <% if (result.hasNextPage() && result.page() < Integer.MAX_VALUE) { %>
            <button class="button button-secondary" type="submit" name="page" value="<%= result.page() + 1 %>">다음</button>
            <% } %>
        </form>
        <% } %>
    </section>
    <% } %>
</main>
</body>
</html>
