<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.admin.AdminMembersDAO.Action,booklog.admin.AdminMembersDAO.Member" %>
<%@ include file="../reading/readingUi.jspf" %>
<%
    Member member = (Member) request.getAttribute("memberDetail");
    Action action = (Action) request.getAttribute("memberAction");
    boolean withdrawal = action == Action.WITHDRAW;
    String error = (String) request.getAttribute("memberActionError");
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><%= action.label() %> 확인 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<%@ include file="header.jspf" %>
<main class="page page-narrow">
    <h1><%= action.label() %> 확인</h1>
    <p><strong><%= text(member.name()) %></strong> (<%= text(member.loginId()) %>) · <%= member.statusLabel() %></p>
    <% if (withdrawal) { %>
    <p class="notice">회원의 개인정보, 인증 정보, 서재, 글, 반응, 도서 등록 요청이 삭제됩니다.
        공통 도서와 사용 중인 공통 표지, 다른 회원의 기록은 유지됩니다.
        신고·제재에 필요한 최소 이력은 탈퇴일 기준 최대 90일간 보관 후 삭제됩니다.</p>
    <% } else if (action == Action.SUSPEND) { %>
    <p class="notice">기존 로그인과 로그인 유지가 해제되고, 이용 정지를 해제할 때까지 일반 회원 기능을 이용할 수 없습니다. 작성한 글은 유지됩니다.</p>
    <% } else { %>
    <p class="notice">이용 정지를 해제하면 회원이 다시 로그인할 수 있습니다.</p>
    <% } %>
    <form action="${pageContext.request.contextPath}/adminMemberChange.do" method="post">
        <input type="hidden" name="csrfToken" value="<%= text((String) request.getAttribute("csrfToken")) %>">
        <input type="hidden" name="memberId" value="<%= member.id() %>">
        <input type="hidden" name="action" value="<%= action.value() %>">
        <div class="field">
            <label for="member-reason">처리 사유 *</label>
            <textarea class="control" id="member-reason" name="reason" rows="4" maxlength="500" required
                <%= error == null ? "" : "aria-invalid=\"true\" aria-describedby=\"member-reason-error\"" %>><%= text((String) request.getAttribute("memberActionReason")) %></textarea>
            <% if (error != null) { %>
            <p id="member-reason-error" class="error" role="alert"><%= text(error) %></p>
            <% } %>
        </div>
        <div class="actions">
            <a class="button button-secondary" href="${pageContext.request.contextPath}/adminMember.do?memberId=<%= member.id() %>">취소</a>
            <button class="button<%= action == Action.RESTORE ? "" : " button-danger" %>" type="submit"><%= action.label() %></button>
        </div>
    </form>
</main>
</body>
</html>
