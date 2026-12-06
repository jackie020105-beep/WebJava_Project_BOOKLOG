<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.reading.ReadingContentController.DeleteForm" %>
<%@ include file="readingUi.jspf" %>
<%
    DeleteForm target = (DeleteForm) request.getAttribute("readingDelete");
    String error = (String) request.getAttribute("readingError");
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>삭제 확인 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <style>.reading-form { max-width: 720px; } .reading-body { white-space: pre-wrap; overflow-wrap: anywhere; } .reading-form textarea { min-height: 170px; }</style>
</head>
<body>
<%@ include file="../book/bookRequestHeader.jspf" %>
<main class="page">
    <h1><%= target.label() %> 삭제</h1>
    <p>선택한 <%= target.label() %>을 삭제할까요?</p>
    <% if (error != null) { %><p class="error" role="alert"><%= text(error) %></p><% } %>
    <form class="reading-form actions" method="post" action="${pageContext.request.contextPath}/readingDeleteProcess.do">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        <input type="hidden" name="kind" value="<%= target.kind() %>">
        <input type="hidden" name="id" value="<%= target.id() %>">
        <% if (target.roundId() != null) { %>
        <input type="hidden" name="roundId" value="<%= target.roundId() %>">
        <% } %>
        <a class="button button-secondary" href="${pageContext.request.contextPath}<%= text(target.cancelPath()) %>">취소</a>
        <button class="button button-danger" type="submit">삭제</button>
    </form>
</main>
</body>
</html>
