<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="java.net.URI,booklog.book.dao.BookRequestDAO.ApprovedBook" %>
<%!
    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private String safeCover(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        try {
            URI uri = URI.create(value);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && uri.getUserInfo() == null
                    ? uri.toASCIIString() : "";
        } catch (IllegalArgumentException error) {
            return "";
        }
    }
%>
<%
    ApprovedBook book = (ApprovedBook) request.getAttribute("approvedRequestBook");
    String notice = (String) request.getAttribute("registeredBookAddNotice");
    String cover = book.hasLocalCover()
            ? request.getContextPath() + "/publicBookCover.do?bookId=" + book.bookId()
            : safeCover(book.coverUrl());
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>공개 도서 상세 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <style>
        .approved-book { display: flex; flex-wrap: wrap; align-items: flex-start; gap: 24px; padding: 20px; border: 1px solid var(--border); border-radius: 8px; background: var(--surface); overflow-wrap: anywhere; }
        .approved-cover { width: 140px; aspect-ratio: 2 / 3; object-fit: contain; }
        .approved-cover-placeholder { display: grid; place-items: center; color: var(--muted); border: 1px solid var(--border); border-radius: 8px; }
        .approved-meta { flex: 1 1 240px; }
        .approved-summary { white-space: pre-wrap; }
    </style>
</head>
<body>
<%@ include file="bookRequestHeader.jspf" %>
<main class="page">
    <p class="intro"><a href="${pageContext.request.contextPath}/myBookRequests.do">내 도서 등록 요청으로 돌아가기</a></p>
    <h1>공개 도서 상세</h1>
    <% if (notice != null) { %>
    <p class="notice" role="status"><%= escapeHtml(notice) %></p>
    <% } %>
    <article class="approved-book">
        <% if (!cover.isEmpty()) { %>
        <img class="approved-cover" src="<%= escapeHtml(cover) %>" alt="도서 표지" referrerpolicy="no-referrer">
        <% } else { %>
        <span class="approved-cover approved-cover-placeholder">표지 없음</span>
        <% } %>
        <div class="approved-meta">
            <h2><%= escapeHtml(book.title()) %></h2>
            <p><%= escapeHtml(book.author()) %><%= book.publisher() == null ? "" : " · " + escapeHtml(book.publisher()) %></p>
            <% if (book.isbn() != null) { %>
            <p>ISBN · <%= escapeHtml(book.isbn()) %></p>
            <% } %>
            <p>도서 출처 · 관리자 등록</p>
            <% if (book.shelfId() != null) { %>
            <a class="button" href="${pageContext.request.contextPath}/myLibrary.do">내 서재 보기</a>
            <% } else { %>
            <form method="post" action="${pageContext.request.contextPath}/registeredBookShelfAdd.do">
                <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                <input type="hidden" name="bookId" value="<%= book.bookId() %>">
                <button class="button" type="submit">내 서재에 담기</button>
            </form>
            <% } %>
            <% if (book.summary() != null && !book.summary().isBlank()) { %>
            <h3>책 소개</h3>
            <p class="approved-summary"><%= escapeHtml(book.summary()) %></p>
            <% } %>
        </div>
    </article>
    <jsp:include page="/WEB-INF/reading/publicFeedback.jsp" />
    <% if (Boolean.TRUE.equals(request.getAttribute("quotesForBook"))) { %>
    <jsp:include page="/WEB-INF/quote/cards.jsp" />
    <% } %>
</main>
</body>
</html>
