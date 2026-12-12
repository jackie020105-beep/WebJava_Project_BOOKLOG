<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.admin.ReportDAO.Category,booklog.admin.ReportDAO.PostTarget" %>
<%!
    private static String reportText(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
%>
<%
    PostTarget target = (PostTarget) request.getAttribute("reportTarget");
    String returnTo = (String) request.getAttribute("reportReturnTo");
    String error = (String) request.getAttribute("reportError");
    String selected = request.getParameter("category");
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>공개 게시물 신고 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<%@ include file="../book/bookRequestHeader.jspf" %>
<main class="page" style="max-width: 720px">
    <h1>이 게시물을 신고할까요?</h1>
    <p class="intro">신고 대상은 공개 <%= target.kindLabel() %>입니다.</p>
    <% if (error != null) { %>
    <p class="error" role="alert"><%= reportText(error) %></p>
    <% } %>
    <form class="field-grid" method="post" action="${pageContext.request.contextPath}/reportSubmit.do">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        <input type="hidden" name="postId" value="<%= target.id() %>">
        <input type="hidden" name="returnTo" value="<%= reportText(returnTo) %>">
        <div class="field field-wide">
            <label for="category">신고 유형</label>
            <select class="control" id="category" name="category" required>
                <option value="">유형 선택</option>
                <% for (Category category : Category.values()) { %>
                <option value="<%= category.name() %>" <%= category.name().equals(selected) ? "selected" : "" %>><%= category.label() %></option>
                <% } %>
            </select>
        </div>
        <div class="field field-wide">
            <label for="reason">신고 사유</label>
            <textarea class="control" id="reason" name="reason" rows="6" aria-describedby="reason-hint" required><%= reportText(request.getParameter("reason")) %></textarea>
            <p id="reason-hint" class="hint">신고 내용을 확인하는 데 필요한 사실만 적어 주세요. 이름, 연락처 등 개인정보 입력은 피해주세요.</p>
        </div>
        <div class="actions field-wide">
            <a href="${pageContext.request.contextPath}<%= reportText(returnTo) %>" class="button button-secondary">취소</a>
            <button type="submit" class="button">신고 접수</button>
        </div>
    </form>
</main>
</body>
</html>
