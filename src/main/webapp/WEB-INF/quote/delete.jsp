<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.quote.QuoteDAO.Quote" %>
<%@ include file="../reading/readingUi.jspf" %>
<% Quote quote = (Quote) request.getAttribute("quoteDelete"); %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>글귀 삭제 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<%@ include file="../book/bookRequestHeader.jspf" %>
<main class="page">
    <h1>글귀를 삭제할까요?</h1>
    <p class="intro">글귀에 연결된 좋아요, 저장과 조회 기록도 삭제됩니다.</p>
    <p class="reading-body"><%= text(quote.body()) %></p>
    <% if (request.getAttribute("quoteError") != null) { %>
    <p role="alert"><%= text((String) request.getAttribute("quoteError")) %></p>
    <% } %>
    <form action="${pageContext.request.contextPath}/quoteDeleteProcess.do" method="post" class="actions">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        <input type="hidden" name="postId" value="<%= quote.id() %>">
        <a class="button button-secondary" href="${pageContext.request.contextPath}/quoteEdit.do?postId=<%= quote.id() %>">취소</a>
        <button class="button button-danger" type="submit">삭제</button>
    </form>
</main>
</body>
</html>
