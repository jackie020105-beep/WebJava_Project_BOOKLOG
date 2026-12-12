<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.admin.ReportDAO.ReportDetail,booklog.admin.ReportDAO.Status,booklog.admin.ReportDAO.Outcome,booklog.admin.ReportDAO.PostState" %>
<%!
    private static String reportText(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
%>
<%
    ReportDetail report = (ReportDetail) request.getAttribute("adminReport");
    var row = report.summary();
    boolean pending = row.status() == Status.PENDING;
    boolean hasEvidence = row.postState() == PostState.PUBLIC || row.postState() == PostState.HIDDEN;
    boolean hidden = row.postState() == PostState.HIDDEN;
    boolean canEnforce = report.hasSubject() && hasEvidence && (pending || row.outcome() == Outcome.VIOLATION);
    String error = (String) request.getAttribute("reportError");
    String identity = (String) request.getAttribute("reportIdentity");
    String action = (String) request.getAttribute("reportAction");
    String reason = error == null ? "" : reportText(request.getParameter("reason"));
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>신고 검토 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<%@ include file="header.jspf" %>
<main class="page" style="max-width:850px">
    <p class="intro"><a href="${pageContext.request.contextPath}/adminReports.do">신고 목록</a></p>
    <h1>신고 검토</h1>
    <% if (error != null) { %>
    <p class="error" role="alert"><%= reportText(error) %></p>
    <% } else if (Boolean.TRUE.equals(request.getAttribute("reportProcessed"))) { %>
    <p class="notice" role="status">신고 처리 내용을 저장했습니다.</p>
    <% } %>

    <section class="reading-context" aria-labelledby="report-description">
        <h2 id="report-description">신고 정보</h2>
        <dl class="profile-list">
            <div class="profile-row"><dt>대상</dt><dd><%= row.kindLabel() %> · <%= row.postState().label() %></dd></div>
            <div class="profile-row"><dt>신고 유형</dt><dd><%= row.category().label() %></dd></div>
            <div class="profile-row"><dt>접수일</dt><dd><%= row.reportedAt() %></dd></div>
            <div class="profile-row"><dt>처리 상태</dt><dd><%= row.status().label() %></dd></div>
        </dl>
        <div class="section-gap">
            <h3>신고자가 입력한 사유</h3>
            <% if (report.reportReason() != null) { %>
            <p class="reading-body"><%= reportText(report.reportReason()) %></p>
            <% } else { %>
            <p>표시할 신고 사유가 없습니다.</p>
            <% } %>
        </div>

        <div class="section-gap">
            <h3>확인 가능한 게시물</h3>
            <% if (hasEvidence) { %>
            <p class="reading-body"><%= reportText(report.body()) %></p>
            <% } else { %>
            <p><%= row.postState() == PostState.PRIVATE ? "게시물이 비공개로 전환되었습니다." : "게시물이 삭제되었습니다." %></p>
            <% } %>
        </div>
    </section>

    <% if (pending) { %>
    <section class="reading-context" aria-labelledby="resolution-heading">
        <h2 id="resolution-heading">신고 처리</h2>
        <form method="post" action="${pageContext.request.contextPath}/adminReportProcess.do" class="field-grid">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <input type="hidden" name="reportId" value="<%= row.id() %>">
            <input type="hidden" name="action" value="RESOLVE">
            <div class="field">
                <label for="outcome">처리 결과</label>
                <select class="control" name="outcome" id="outcome" required>
                    <option value="">결과 선택</option>
                    <% for (Outcome outcome : Outcome.values()) {
                        if (outcome == Outcome.VIOLATION && !hasEvidence) { continue; }
                    %>
                    <option value="<%= outcome.name() %>" <%= "RESOLVE".equals(action) && outcome.name().equals(request.getParameter("outcome")) ? "selected" : "" %>><%= outcome.label() %></option>
                    <% } %>
                </select>
            </div>
            <div class="field field-wide">
                <label for="resolution-reason">처리 사유</label>
                <textarea class="control" id="resolution-reason" name="reason" rows="4" required><%= "RESOLVE".equals(action) ? reason : "" %></textarea>
            </div>
            <div class="actions field-wide">
                <button class="button" type="submit">처리 결과 저장</button>
            </div>
        </form>
    </section>
    <% } else { %>
    <section class="reading-context" aria-labelledby="resolution-heading">
        <h2 id="resolution-heading">처리 결과</h2>
        <p><strong><%= row.outcome().label() %></strong> · <%= reportText(report.handledAt()) %></p>
        <p class="reading-body"><%= reportText(report.handledReason()) %></p>
    </section>
    <% } %>

    <% if ((canEnforce && (!hidden || !report.warned())) || (hidden && report.hasSubject())) { %>
    <section class="reading-context" aria-labelledby="action-heading">
        <h2 id="action-heading">게시물 조치</h2>
        <form method="post" action="${pageContext.request.contextPath}/adminReportProcess.do">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <input type="hidden" name="reportId" value="<%= row.id() %>">
            <input type="hidden" name="outcome" value="VIOLATION">
            <div class="field">
                <label for="action-reason">조치 사유</label>
                <textarea class="control" id="action-reason" name="reason" rows="4" required><%= "WARN".equals(action) || "HIDE".equals(action) || "RESTORE".equals(action) ? reason : "" %></textarea>
            </div>
            <div class="actions">
                <% if (canEnforce && !report.warned()) { %>
                <button class="button button-secondary" name="action" value="WARN" type="submit"><%= pending ? "위반 확인 후 경고" : "경고" %></button>
                <% } %>
                <% if (canEnforce && !hidden) { %>
                <button class="button button-danger" name="action" value="HIDE" type="submit"><%= pending ? "위반 확인 후 숨기기" : "숨기기" %></button>
                <% } %>
                <% if (hidden && report.hasSubject()) { %>
                <button class="button button-secondary" name="action" value="RESTORE" type="submit">복원</button>
                <% } %>
            </div>
        </form>
    </section>
    <% } %>

    <% if (report.anonymous() && report.hasSubject()) { %>
    <section class="reading-context" aria-labelledby="identity-heading">
        <h2 id="identity-heading">익명 작성자 확인</h2>
        <% if (identity != null) { %>
        <p role="status" class="notice">작성자 아이디 <strong><%= reportText(identity) %></strong> · 열람 이력이 기록되었습니다.</p>
        <% } %>
        <form method="post" action="${pageContext.request.contextPath}/adminReportProcess.do">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <input type="hidden" name="reportId" value="<%= row.id() %>">
            <input type="hidden" name="action" value="IDENTITY_VIEW">
            <div class="field">
                <label for="identity-reason">신원 확인 사유</label>
                <textarea class="control" id="identity-reason" name="reason" rows="2" required><%= "IDENTITY_VIEW".equals(action) ? reason : "" %></textarea>
            </div>
            <div class="actions">
                <button class="button button-secondary" type="submit">익명 작성자 확인</button>
            </div>
        </form>
    </section>
    <% } %>
</main>
</body>
</html>
