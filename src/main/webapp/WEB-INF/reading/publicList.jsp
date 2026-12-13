<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.reading.PublicReadingListDAO.Page,booklog.reading.PublicReadingListDAO.Sort,booklog.reading.PublicReadingListDAO.Entry" %>
<%@ include file="readingUi.jspf" %>
<%
    Page notes = (Page) request.getAttribute("publicReadingList");
    Sort sort = (Sort) request.getAttribute("publicReadingSort");
    String month = (String) request.getAttribute("publicReadingMonth");
    String maxMonth = (String) request.getAttribute("publicReadingMaxMonth");
    int pageNumber = (Integer) request.getAttribute("publicReadingPage");
    String paging = request.getContextPath() + "/publicReadingNotes.do?month=" + month + "&sort=" + sort.code() + "&page=";
    var selection = notes == null ? null : notes.selection();
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>공개 독후감 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<%@ include file="../book/bookRequestHeader.jspf" %>
<main class="page">
    <h1>공개 독후감</h1>
    <% if (notes == null) { %>
    <p class="error" role="alert">목록을 불러오지 못했습니다. 다시 시도해 주세요.</p>
    <a class="button button-secondary" href="<%= text(paging + pageNumber) %>">다시 시도</a>
    <% } else { %>
    <section class="reading-context" aria-labelledby="selected-reading">
        <h2 id="selected-reading">월별 선정작</h2>
        <form class="actions" method="get" action="${pageContext.request.contextPath}/publicReadingNotes.do">
            <input type="hidden" name="sort" value="<%= sort.code() %>">
            <label for="selection-month">대상 월</label>
            <input class="control" type="month" id="selection-month" name="month" value="<%= month %>" max="<%= maxMonth %>" required>
            <button class="button button-secondary" type="submit">보기</button>
        </form>
        <% if (selection != null) { %>
        <article data-selected-note-id="<%= selection.note().id() %>">
            <p><strong><%= text(selection.note().title()) %></strong> · <%= text(selection.note().author()) %></p>
            <p class="hint">발표일 <%= text(selection.publishedOn()) %></p>
            <h3>선정 이유</h3>
            <p class="reading-body" style="white-space: pre-wrap; overflow-wrap: anywhere"><%= text(selection.reason()) %></p>
            <a href="${pageContext.request.contextPath}/publicReadingNote.do?postId=<%= selection.note().id() %>">선정 글 보기</a>
        </article>
        <% } else if (Boolean.TRUE.equals(request.getAttribute("publicReadingAwaitingPublication"))) { %>
        <p>선정작은 매월 5일에 발표합니다.</p>
        <% } else { %>
        <p>공개된 선정작이 없습니다.</p>
        <% } %>
    </section>
    <section aria-labelledby="all-reading">
        <h2 id="all-reading">전체 독후감</h2>
        <form class="actions" method="get" action="${pageContext.request.contextPath}/publicReadingNotes.do">
            <input type="hidden" name="month" value="<%= month %>">
            <label for="reading-sort">정렬</label>
            <select class="control" id="reading-sort" name="sort">
                <% for (Sort option : Sort.values()) { %>
                <option value="<%= option.code() %>" <%= sort == option ? "selected" : "" %>><%= option.label() %></option>
                <% } %>
            </select>
            <button class="button button-secondary" type="submit">정렬 적용</button>
        </form>
        <% if (notes.entries().isEmpty()) { %>
        <p>이 페이지에 공개 독후감이 없습니다.</p>
        <% } %>
        <% for (Entry note : notes.entries()) { %>
        <article class="reading-context" data-note-id="<%= note.id() %>">
            <h3><a href="${pageContext.request.contextPath}/publicReadingNote.do?postId=<%= note.id() %>"><%= text(note.title()) %> 독후감</a></h3>
            <p class="hint"><%= "DAILY".equals(note.kind()) ? "날짜별 독후감" : "최종 독후감" %> ·
                <%= text(note.author()) %> · <time datetime="<%= text(note.created()) %>"><%= text(note.created()) %></time></p>
            <p style="white-space: pre-wrap; overflow-wrap: anywhere"><%= text(note.excerpt()) %></p>
            <p class="hint">조회 <%= note.views() %> · 좋아요 <%= note.likes() %></p>
        </article>
        <% } %>
        <% if (pageNumber > 1 || notes.hasNext()) { %>
        <nav class="actions" aria-label="독후감 목록 페이지">
            <% if (pageNumber > 1) { %><a href="<%= text(paging + (pageNumber - 1)) %>">이전</a><% } %>
            <span aria-current="page"><%= pageNumber %></span>
            <% if (notes.hasNext()) { %><a href="<%= text(paging + (pageNumber + 1L)) %>">다음</a><% } %>
        </nav>
        <% } %>
    </section>
    <% } %>
</main>
</body>
</html>
