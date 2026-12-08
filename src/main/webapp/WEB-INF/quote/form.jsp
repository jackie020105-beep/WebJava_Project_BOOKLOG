<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.quote.QuoteController.Form,booklog.quote.QuoteDAO.Source" %>
<%@ include file="../reading/readingUi.jspf" %>
<% Form entry = (Form) request.getAttribute("quoteForm"); %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>글귀 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<%@ include file="../book/bookRequestHeader.jspf" %>
<main class="page">
    <h1><%= entry.id() == null ? "글귀 등록" : "글귀 수정" %></h1>
    <% if (request.getAttribute("quoteError") != null) { %>
    <p class="error" role="alert"><%= text((String) request.getAttribute("quoteError")) %></p>
    <% } %>
    <% if (entry.sources().isEmpty()) { %>
    <p class="intro">도서 찾기에서 책을 내 서재에 담으면 글귀를 남길 수 있어요.</p>
    <a class="button" href="${pageContext.request.contextPath}/bookSearch.do">도서 찾기</a>
    <% } else { %>
    <form action="${pageContext.request.contextPath}/quoteSave.do" method="post" style="max-width:720px">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        <div class="field">
            <label for="source-book">출처 도서</label>
            <% if (entry.id() == null) { %>
            <select id="source-book" class="control" name="shelfId" required>
                <option value="">책을 선택해 주세요</option>
                <% for (Source book : entry.sources()) { %>
                <option value="<%= book.shelfId() %>" <%= Long.valueOf(book.shelfId()).equals(entry.shelfId()) ? "selected" : "" %>><%= text(book.title()) %></option>
                <% } %>
            </select>
            <% } else { %>
            <input type="hidden" name="postId" value="<%= entry.id() %>">
            <input type="text" class="control" id="source-book" value="<%= text(entry.sources().getFirst().title()) %>" readonly>
            <% } %>
        </div>
        <div class="field">
            <label for="quote-page">페이지 번호 (선택)</label>
            <input type="number" class="control" id="quote-page" name="pageNo" min="1" max="999999999" step="1" value="<%= text(entry.pageNo()) %>">
        </div>
        <div class="field">
            <label for="quote-body">글귀 (500자 이내)</label>
            <textarea class="control" id="quote-body" name="body" maxlength="500" rows="5" required><%= text(entry.body()) %></textarea>
            <p class="intro">글귀는 출처 도서와 현재 닉네임으로 공개됩니다.</p>
        </div>
        <div class="actions">
            <a class="button button-secondary" href="${pageContext.request.contextPath}/quotes.do">취소</a>
            <button type="submit" class="button">글귀 저장</button>
        </div>
    </form>
    <% if (entry.id() != null) { %>
        <p><a class="button button-danger" href="${pageContext.request.contextPath}/quoteDelete.do?postId=<%= entry.id() %>">글귀 삭제</a></p>
    <% } } %>
</main>
</body>
</html>
