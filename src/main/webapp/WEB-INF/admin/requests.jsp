<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="java.util.List,booklog.admin.AdminRequestsDAO.RequestItem,booklog.admin.AdminRequestsDAO.Status" %>
<%!
    private static String escapeRequestValue(String value) {
        return value == null ? "—" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
%>
<%
    List<?> requests = (List<?>) request.getAttribute("adminBookRequests");
    Status selected = (Status) request.getAttribute("requestStatus");
    String notice = (String) request.getAttribute("adminBookRequestNotice");
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>도서 등록 요청 관리 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <style>
        .request-filter { display: flex; align-items: end; gap: 12px; flex-wrap: wrap; margin-block: 24px; }
        .request-table { width: 100%; border-collapse: collapse; text-align: left; }
        .request-table th, .request-table td { padding: 14px; border-bottom: 1px solid var(--border); overflow-wrap: anywhere; }
        .request-table th { background: var(--soft); white-space: nowrap; }
        .request-table td:first-child { max-width: 27rem; }
        .request-table td:last-child { white-space: nowrap; }
        .request-status { display: inline-block; border-radius: 1rem; padding: 2px 9px; background: var(--soft); color: var(--primary); font-weight: 700; }
    </style>
</head>
<body>
<%@ include file="header.jspf" %>
<main class="page">
    <h1>도서 등록 요청 관리</h1>
    <% if (notice != null) { %>
    <p class="notice" role="status"><%= escapeRequestValue(notice) %></p>
    <% } %>
    <form class="request-filter" method="get" action="${pageContext.request.contextPath}/adminBookRequests.do">
        <div class="field">
            <label for="status">처리 상태</label>
            <select class="control" id="status" name="status">
                <option value="">전체</option>
                <% for (Status status : Status.values()) { %>
                <option value="<%= status.name() %>" <%= selected == status ? "selected" : "" %>><%= status.label() %></option>
                <% } %>
            </select>
        </div>
        <button class="button" type="submit">조회</button>
    </form>

    <% if (requests.isEmpty()) { %>
    <p class="notice"><%= selected == null ? "도서 등록 요청이 없습니다." : "선택한 상태의 도서 등록 요청이 없습니다." %></p>
    <% } else { %>
    <div style="overflow-x: auto">
        <table class="request-table">
            <thead>
                <tr><th scope="col">도서 제목</th><th scope="col">요청자</th><th scope="col">제출일</th><th scope="col">처리 상태</th></tr>
            </thead>
            <tbody>
                <% for (Object requestItem : requests) {
                    RequestItem row = (RequestItem) requestItem;
                %>
                <tr>
                    <td><a href="${pageContext.request.contextPath}/adminBookRequest.do?requestId=<%= row.id() %>"><%= escapeRequestValue(row.title()) %></a></td>
                    <td><%= escapeRequestValue(row.requester()) %></td>
                    <td><%= escapeRequestValue(row.requestedAt()) %></td>
                    <td><span class="request-status"><%= row.status().label() %></span></td>
                </tr>
                <% } %>
            </tbody>
        </table>
    </div>
    <% } %>
</main>
</body>
</html>
