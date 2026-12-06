<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="java.net.URI,booklog.book.vo.Book,booklog.shelf.vo.ShelfDetail" %>
<%!
    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private String coverUrl(String value) {
        if (value == null) {
            return null;
        }
        try {
            URI uri = URI.create(value);
            return uri.getHost() != null
                    && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    ? uri.toASCIIString() : null;
        } catch (IllegalArgumentException error) {
            return null;
        }
    }


%>
<%
    ShelfDetail detail = (ShelfDetail) request.getAttribute("shelfDetail");
    ShelfDetail.Round selected = (ShelfDetail.Round) request.getAttribute("selectedRound");
    Book book = detail.book();
    String cover = coverUrl(book.coverUrl());
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><%= escapeHtml(book.title()) %> | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <style>
        .detail-layout { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1.4fr); gap: 24px; margin-top: 24px; }
        .detail-card { min-width: 0; padding: 24px; border: 1px solid var(--border); border-radius: 8px; background: var(--surface); overflow-wrap: anywhere; }
        .book-cover { display: grid; place-items: center; margin: 0 auto 20px; width: min(100%, 180px); aspect-ratio: 2 / 3; border-radius: 8px; background: var(--soft); color: var(--muted); }
        img.book-cover { height: auto; object-fit: contain; }
        .book-meta { color: var(--muted); text-align: center; }
        .book-meta h2 { color: var(--text); }
        .book-summary { margin-top: 16px; white-space: pre-wrap; }
        .round-selector { display: flex; align-items: end; flex-wrap: wrap; gap: 12px; margin-bottom: 20px; }
        .round-selector .field { flex: 1; min-width: min(100%, 160px); }
        .round-edit { padding-top: 18px; border-top: 1px solid var(--border); }
        .round-edit .actions { flex-wrap: wrap; }
        .round-edit .notice { margin-bottom: 16px; }
        .round-edit .hint { margin-top: 4px; }
        .shelf-delete { display: flex; justify-content: flex-end; margin-top: 24px; padding-top: 20px; border-top: 1px solid var(--border); }
        @media (max-width: 640px) { .detail-layout { grid-template-columns: minmax(0, 1fr); } }
    </style>
</head>
<body>
<header class="site-header">
    <div class="site-bar">
        <a class="brand" href="${pageContext.request.contextPath}/myLibrary.do">BOOKLOG</a>
        <nav class="site-nav" aria-label="주 메뉴">
            <a href="${pageContext.request.contextPath}/myLibrary.do">내 서재</a>
            <a href="${pageContext.request.contextPath}/myProfile.do">내 정보</a>
            <form method="post" action="${pageContext.request.contextPath}/logout.do">
                <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                <button class="nav-button" type="submit">로그아웃</button>
            </form>
        </nav>
    </div>
</header>
<main class="page">
    <p class="intro"><a href="${pageContext.request.contextPath}/myLibrary.do">내 서재로 돌아가기</a></p>
    <h1>내 서재 도서 상세</h1>
    <div class="detail-layout">
        <section class="detail-card" aria-labelledby="book-title">
            <% if (cover == null) { %>
                <div class="book-cover">표지 없음</div>
            <% } else { %>
                <img class="book-cover" src="<%= escapeHtml(cover) %>" alt="" referrerpolicy="no-referrer">
            <% } %>
            <div class="book-meta">
                <h2 id="book-title"><%= escapeHtml(book.title()) %></h2>
                <p><%= escapeHtml(book.author()) %><%= book.publisher() == null ? "" : " · " + escapeHtml(book.publisher()) %></p>
            </div>
            <% if (detail.summary() != null && !detail.summary().isBlank()) { %>
                <p class="book-summary"><%= escapeHtml(detail.summary()) %></p>
            <% } %>
        </section>
        <section class="detail-card" aria-labelledby="round-heading">
            <h2 id="round-heading">회독 기록</h2>
            <% if (selected == null) { %>
                <p>등록된 회독이 없습니다.</p>
            <% } else { %>
                <form class="round-selector" method="get" action="${pageContext.request.contextPath}/myLibraryDetail.do">
                    <input type="hidden" name="shelfId" value="<%= detail.shelfId() %>">
                    <div class="field">
                        <label for="round">회독 선택</label>
                        <select class="control" id="round" name="roundId">
                            <% for (ShelfDetail.Round round : detail.rounds()) { %>
                                <option value="<%= round.roundId() %>" <%= round.roundId() == selected.roundId() ? "selected" : "" %>><%= round.roundNo() %>회독</option>
                            <% } %>
                        </select>
                    </div>
                    <button class="button button-secondary" type="submit">보기</button>
                </form>
                <jsp:include page="readingRoundEdit.jsp" />
            <% } %>
        </section>
    </div>
    <div class="shelf-delete">
        <a class="button button-danger" href="${pageContext.request.contextPath}/myLibraryDelete.do?shelfId=<%= detail.shelfId() %><%= selected == null ? "" : "&amp;roundId=" + selected.roundId() %>">서재 삭제</a>
    </div>
</main>
<footer class="site-footer"><p>BOOKLOG · 책과 생각이 쌓이는 곳</p></footer>
</body>
</html>
