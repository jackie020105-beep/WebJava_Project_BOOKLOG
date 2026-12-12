<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.admin.AdminModerationHistoryDAO.Entry,booklog.admin.AdminModerationHistoryDAO.HistoryPage,booklog.admin.ReportDAO.Category,booklog.admin.ReportDAO.Status,booklog.admin.ReportDAO.Outcome" %>
<%@ include file="../reading/readingUi.jspf" %>
<%!
    private String typeLabel(String code, Long reportId) {
        return switch (code) {
            case "REPORT" -> "신고";
            case "WARN" -> "경고";
            case "HIDE" -> "게시물 숨김";
            case "RESTORE" -> reportId == null ? "이용 정지 해제" : "게시물 복원";
            case "IDENTITY_VIEW" -> "익명 작성자 확인";
            case "SUSPEND" -> "이용 정지";
            case "WITHDRAW" -> "탈퇴 처리";
            default -> code;
        };
    }

    private String postKindLabel(String kind) {
        if (kind == null) {
            return "게시물";
        }
        return switch (kind) {
            case "QUOTE" -> "글귀";
            case "DAILY" -> "날짜별 독후감";
            case "FINAL" -> "최종 독후감";
            case "REVIEW" -> "리뷰";
            default -> kind;
        };
    }
%>
<%
    HistoryPage history = (HistoryPage) request.getAttribute("moderationHistory");
    Long memberId = (Long) request.getAttribute("historyMemberId");
    String action = (String) request.getAttribute("historyAction");
    int number = (Integer) request.getAttribute("historyPageNumber");
    String basePath = request.getContextPath() + "/adminModerationHistory.do?memberId="
            + (memberId == null ? "" : memberId)
            + "&action=" + (action == null ? "" : action) + "&page=";
    String[] codes = {"REPORT", "WARN", "HIDE", "RESTORE", "IDENTITY_VIEW", "SUSPEND", "WITHDRAW"};
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>신고·경고·제재 이력 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <style>
        .history-filter { display: flex; align-items: end; flex-wrap: wrap; gap: 12px; margin-block: 20px; }
        .history-table-wrap { overflow-x: auto; }
        .history-table { width: 100%; border-collapse: collapse; text-align: start; }
        .history-table th, .history-table td { padding: 12px; border-bottom: 1px solid var(--border); vertical-align: top; text-align: start; }
        .history-table th { white-space: nowrap; }
        .history-time { white-space: nowrap; }
        .history-reason { min-width: 12rem; white-space: pre-wrap; overflow-wrap: anywhere; }
        .history-pages { justify-content: center; }
    </style>
</head>
<body>
<%@ include file="header.jspf" %>
<main class="page">
    <h1>신고·경고·제재 이력</h1>
    <form class="history-filter" method="get" action="${pageContext.request.contextPath}/adminModerationHistory.do">
        <div class="field">
            <label for="history-member">회원 식별번호</label>
            <input class="control" id="history-member" name="memberId" inputmode="numeric" pattern="[1-9][0-9]{0,18}"
                   maxlength="19" value="<%= memberId == null ? "" : memberId %>">
        </div>
        <div class="field">
            <label for="history-action">조치 유형</label>
            <select class="control" id="history-action" name="action">
                <option value="">전체</option>
                <% for (String code : codes) { %>
                <option value="<%= code %>"<%= code.equals(action) ? " selected" : "" %>><%= "RESTORE".equals(code) ? "게시물 복원·정지 해제" : typeLabel(code, null) %></option>
                <% } %>
            </select>
        </div>
        <button class="button" type="submit">조회</button>
        <% if (memberId != null || action != null) { %>
        <a class="button button-secondary" href="${pageContext.request.contextPath}/adminModerationHistory.do">초기화</a>
        <% } %>
    </form>
    <% if (history.entries().isEmpty()) { %>
    <p class="intro">조회할 이력이 없습니다.</p>
    <% } else { %>
    <div class="history-table-wrap">
        <table class="history-table" aria-label="신고·경고·제재 이력">
            <thead>
                <tr>
                    <th scope="col">유형</th><th scope="col">회원 식별번호</th><th scope="col">신고·게시물</th>
                    <th scope="col">처리 관리자·일시</th><th scope="col">처리 사유</th><th scope="col">보존 기한</th>
                </tr>
            </thead>
            <tbody>
                <% for (Entry entry : history.entries()) { %>
                <tr>
                    <th scope="row"><%= text(typeLabel(entry.type(), entry.postId())) %>
                        <% if (entry.category() != null) { %><br><%= text(Category.valueOf(entry.category()).label()) %><% } %>
                    </th>
                    <td><%= entry.memberId() %>
                        <% if (entry.partyRole() != null) { %><br><%= "REPORTER".equals(entry.partyRole()) ? "신고자" : "신고 대상" %><% } %>
                    </td>
                    <td>
                        <% if (entry.reportId() != null) { %>신고 <%= entry.reportId() %><br><% } %>
                        <% if (entry.postId() != null) { %><%= text(postKindLabel(entry.postKind())) %> <%= entry.postId() %><br><% } %>
                        <% if (entry.status() != null) { %><%= text(Status.valueOf(entry.status()).label()) %><% } %>
                        <% if (entry.outcome() != null) { %> · <%= text(Outcome.valueOf(entry.outcome()).label()) %><% } %>
                        <% if (entry.reportId() == null && entry.postId() == null) { %>—<% } %>
                    </td>
                    <td class="history-time">
                        <% if (entry.adminId() != null) { %>관리자 <%= entry.adminId() %><br><% } %>
                        <%= text(entry.occurredAt()) %>
                        <% if (entry.handledAt() != null) { %><br>처리 <%= text(entry.handledAt()) %><% } %>
                    </td>
                    <td class="history-reason"><%= entry.reason() == null ? "—" : text(entry.reason()) %></td>
                    <td class="history-time">
                        <% if (entry.retainUntil() != null) { %>
                        <%= text(entry.retainUntil()) %><br>탈퇴 <%= text(entry.withdrawnAt()) %>
                        <% } else { %>—<% } %>
                    </td>
                </tr>
                <% } %>
            </tbody>
        </table>
    </div>
    <% } %>
    <% if (number > 1 || history.hasMore()) { %>
    <nav class="actions history-pages" aria-label="조치 이력 페이지">
        <% if (number > 1) { %><a class="button button-secondary" href="<%= text(basePath + (number - 1)) %>">이전</a><% } %>
        <span class="button" aria-current="page"><%= number %></span>
        <% if (history.hasMore()) { %><a class="button button-secondary" href="<%= text(basePath + ((long) number + 1)) %>">다음</a><% } %>
    </nav>
    <% } %>
</main>
</body>
</html>
