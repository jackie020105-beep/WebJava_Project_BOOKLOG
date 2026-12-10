<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="java.util.List,booklog.book.dao.BookRequestDAO.RequestRow" %>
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
    List<?> requests = (List<?>) request.getAttribute("bookRequests");
    String error = (String) request.getAttribute("bookRequestError");
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>내 도서 등록 요청 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <style>
        .requested-books { list-style: none; padding: 0; margin: 24px 0; display: grid; gap: 12px; }
        .requested-books li { padding: 16px; border: 1px solid var(--border); border-radius: 8px; background: var(--surface); overflow-wrap: anywhere; }
        .requested-books h2 { margin: 0 0 8px; }
        .request-reason { white-space: pre-wrap; }
    </style>
</head>
<body>
<%@ include file="bookRequestHeader.jspf" %>
<main class="page">
    <h1>내 도서 등록 요청</h1>
    <a class="button" href="${pageContext.request.contextPath}/bookRequest.do">새 등록 요청</a>
    <% if (Boolean.TRUE.equals(request.getAttribute("bookRequestCreated"))) { %>
    <p class="notice" role="status">도서 등록 요청이 접수되었습니다.</p>
    <% } %>
    <% if (error != null) { %>
    <p class="error" role="alert"><%= escapeHtml(error) %></p>
    <% } else if (requests.isEmpty()) { %>
    <p>등록 요청이 없습니다.</p>
    <% } else { %>
    <ul class="requested-books">
        <% for (Object item : requests) {
            RequestRow row = (RequestRow) item;
        %>
        <li>
            <h2><%= escapeHtml(row.title()) %></h2>
            <p><%= escapeHtml(row.author()) %> · <%= escapeHtml(row.requestedAt()) %> 접수</p>
            <p>처리 상태 · <strong><%= row.statusLabel() %></strong></p>
            <% if (row.hasCover()) { %>
            <p><a href="${pageContext.request.contextPath}/bookRequestCover.do?requestId=<%= row.id() %>">첨부 표지 보기</a></p>
            <% } %>
            <% if ("REJECTED".equals(row.status())) { %>
            <% if (row.decisionReason() != null && !row.decisionReason().isBlank()) { %>
            <p class="request-reason">반려 사유 · <%= escapeHtml(row.decisionReason()) %></p>
            <% } %>
            <a class="button button-secondary" href="${pageContext.request.contextPath}/bookRequest.do?priorRequestId=<%= row.id() %>">보완·재요청</a>
            <% } else if ("APPROVED".equals(row.status())) { %>
            <% if (row.decisionReason() != null && !row.decisionReason().isBlank()) { %>
            <p class="request-reason">승인 사유 · <%= escapeHtml(row.decisionReason()) %></p>
            <% } %>
            <a class="button button-secondary" href="${pageContext.request.contextPath}/approvedRequestBook.do?requestId=<%= row.id() %>">등록된 책 보기</a>
            <% } %>
        </li>
        <% } %>
    </ul>
    <% } %>
</main>
</body>
</html>
