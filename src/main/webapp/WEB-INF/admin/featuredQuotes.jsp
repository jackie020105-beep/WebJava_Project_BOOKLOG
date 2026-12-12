<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="java.net.URLEncoder,java.nio.charset.StandardCharsets,booklog.admin.FeaturedQuotesDAO.Panel" %>
<%!
    private static String featuredText(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
%>
<%
    Panel featuredPanel = (Panel) request.getAttribute("adminFeaturedQuotes");
    String featuredDay = (String) request.getAttribute("adminFeaturedDate");
    String featuredQuery = (String) request.getAttribute("adminFeaturedQuery");
    String featuredNotice = (String) request.getAttribute("adminFeaturedQuoteNotice");
    String featuredError = (String) request.getAttribute("adminFeaturedQuoteError");
    int featuredPage = (Integer) request.getAttribute("adminFeaturedPage");
    String featuredPageUrl = request.getContextPath() + "/adminFeaturedQuotes.do?date=" + featuredDay
            + "&amp;q=" + URLEncoder.encode(featuredQuery, StandardCharsets.UTF_8) + "&amp;page=";
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>추천 글귀 선정 관리 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <style>
        .feature-filters { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; gap: 12px; align-items: end; }
        .feature-columns { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 24px; }
        .feature-card { display: grid; gap: 12px; margin-top: 12px; }
        .feature-card .actions, .feature-card .intro { margin: 0; }
        .feature-card .field { flex: 1 1 160px; }
        .feature-pagination { justify-content: center; }
        @media (max-width: 760px) {
            .feature-columns { grid-template-columns: 1fr; }
            .feature-filters { grid-template-columns: minmax(0, 1fr) auto; }
            .feature-filters .field:first-child { grid-column: 1 / -1; }
        }
    </style>
</head>
<body>
<%@ include file="header.jspf" %>
<main class="page">
    <h1>추천 글귀 선정 관리</h1>
    <% if (featuredNotice != null) { %><p class="notice" role="status"><%= featuredText(featuredNotice) %></p><% } %>
    <% if (featuredError != null) { %><p class="error" role="alert"><%= featuredText(featuredError) %></p><% } %>
    <form class="feature-filters section-gap" method="get" action="${pageContext.request.contextPath}/adminFeaturedQuotes.do">
        <div class="field">
            <label for="featured-date">추천 날짜 (한국시간)</label>
            <input class="control" id="featured-date" type="date" name="date" min="0001-01-01" max="9999-12-31" required value="<%= featuredText(featuredDay) %>">
        </div>
        <div class="field">
            <label for="featured-query">후보 검색</label>
            <input class="control" id="featured-query" type="search" name="q" maxlength="200" value="<%= featuredText(featuredQuery) %>"
                   placeholder="글귀, 작성자 또는 도서">
        </div>
        <button class="button" type="submit">조회</button>
    </form>
    <div class="feature-columns section-gap">
        <section aria-label="공개 글귀 후보">
            <h2>공개 글귀 후보</h2>
            <% if (featuredPanel.candidates().isEmpty()) { %><p class="notice">조건에 맞는 공개 글귀가 없습니다.</p><% } %>
            <% for (var candidate : featuredPanel.candidates()) { %>
            <article class="reading-context feature-card" data-quote-id="<%= candidate.id() %>">
                <p class="reading-body"><%= featuredText(candidate.body()) %></p>
                <p class="intro"><%= featuredText(candidate.bookTitle()) %> · <%= featuredText(candidate.author()) %></p>
                <form class="actions" method="post" action="${pageContext.request.contextPath}/adminFeaturedQuoteSelect.do">
                    <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                    <input type="hidden" name="date" value="<%= featuredText(featuredDay) %>">
                    <input type="hidden" name="postId" value="<%= candidate.id() %>">
                    <div class="field">
                        <label for="feature-reason-<%= candidate.id() %>">추천 이유 (필수)</label>
                        <input class="control" id="feature-reason-<%= candidate.id() %>" name="reason" required maxlength="1000">
                    </div>
                    <button class="button" type="submit">추천에 추가</button>
                </form>
            </article>
            <% } %>
            <% if (featuredPage > 1 || featuredPanel.hasNext()) { %>
            <nav class="actions feature-pagination" aria-label="글귀 후보 페이지">
                <% if (featuredPage > 1) { %><a class="button button-secondary" href="<%= featuredPageUrl + (featuredPage - 1) %>">이전</a><% } %>
                <span aria-current="page"><%= featuredPage %></span>
                <% if (featuredPanel.hasNext()) { %><a class="button button-secondary" href="<%= featuredPageUrl + (featuredPage + 1) %>">다음</a><% } %>
            </nav>
            <% } %>
        </section>
        <section aria-label="선정한 글귀">
            <h2><%= featuredText(featuredDay) %> 추천 글귀</h2>
            <% if (featuredPanel.selected().isEmpty()) { %><p class="notice">선정한 글귀가 없습니다.</p><% } %>
            <% for (var selection : featuredPanel.selected()) { %>
            <article class="reading-context feature-card" data-feature-id="<%= selection.id() %>"
                     data-quote-id="<%= selection.quote().id() %>">
                <p class="hint"><%= selection.published() ? "공개 중" : "공개 예정" %></p>
                <p class="reading-body"><%= featuredText(selection.quote().body()) %></p>
                <p class="intro"><%= featuredText(selection.quote().bookTitle()) %> · <%= featuredText(selection.quote().author()) %></p>
                <p class="reading-body"><strong>추천 이유</strong> <%= featuredText(selection.reason()) %></p>
                <form class="actions" method="post" action="${pageContext.request.contextPath}/adminFeaturedQuoteCancel.do">
                    <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                    <input type="hidden" name="date" value="<%= featuredText(featuredDay) %>">
                    <input type="hidden" name="featureId" value="<%= selection.id() %>">
                    <div class="field">
                        <label for="feature-cancel-<%= selection.id() %>">해제 이유</label>
                        <input class="control" id="feature-cancel-<%= selection.id() %>" name="reason" maxlength="1000">
                    </div>
                    <button class="button button-secondary" type="submit">추천 해제</button>
                </form>
            </article>
            <% } %>
        </section>
    </div>
</main>
</body>
</html>
