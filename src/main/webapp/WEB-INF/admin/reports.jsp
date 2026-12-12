<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="java.util.List,booklog.admin.ReportDAO.ReportSummary,booklog.admin.ReportDAO.Status" %>
<%
    List<?> reports = (List<?>) request.getAttribute("adminReports");
    Status selected = (Status) request.getAttribute("reportStatus");
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>신고 관리 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<%@ include file="header.jspf" %>
<main class="page">
    <h1>신고 목록</h1>
    <div class="actions actions-split">
        <form method="get" action="${pageContext.request.contextPath}/adminReports.do" style="display:flex;align-items:end;gap:12px">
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
        <% if (Boolean.TRUE.equals(request.getAttribute("mayViewModerationHistory"))) { %>
        <a class="button button-secondary" href="${pageContext.request.contextPath}/adminModerationHistory.do">조치 이력 보기</a>
        <% } %>
    </div>

    <% if (reports.isEmpty()) { %>
    <p class="notice section-gap">조회할 신고가 없습니다.</p>
    <% } else { %>
    <div class="reading-context" style="overflow-x:auto">
        <table style="width:100%;text-align:left;border-spacing:12px">
            <thead>
                <tr><th scope="col">대상 종류</th><th scope="col">대상 상태</th><th scope="col">신고 유형</th>
                    <th scope="col">접수일</th><th scope="col">처리 상태</th><th scope="col">검토</th></tr>
            </thead>
            <tbody>
                <% for (Object item : reports) {
                    ReportSummary report = (ReportSummary) item;
                %>
                <tr>
                    <td><%= report.kindLabel() %></td>
                    <td><%= report.postState().label() %></td>
                    <td><%= report.category().label() %></td>
                    <td><%= report.reportedAt() %></td>
                    <td><%= report.status().label() %></td>
                    <td><a href="${pageContext.request.contextPath}/adminReport.do?reportId=<%= report.id() %>">신고 검토</a></td>
                </tr>
                <% } %>
            </tbody>
        </table>
    </div>
    <% } %>
</main>
</body>
</html>
