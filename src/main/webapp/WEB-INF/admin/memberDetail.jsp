<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.admin.AdminMembersDAO.Action,booklog.admin.AdminMembersDAO.Member" %>
<%@ include file="../reading/readingUi.jspf" %>
<%
    Member member = (Member) request.getAttribute("memberDetail");
    Action statusAction = member.suspended() ? Action.RESTORE : Action.SUSPEND;
    String confirmPath = request.getContextPath() + "/adminMemberConfirm.do?memberId=" + member.id() + "&action=";
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>회원 상세 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <style>
        .member-details { display: grid; grid-template-columns: max-content minmax(0, 1fr); gap: 12px 24px; margin-block: 24px; }
        .member-details dt { font-weight: 700; }
        .member-details dd { margin: 0; overflow-wrap: anywhere; }
    </style>
</head>
<body>
<%@ include file="header.jspf" %>
<main class="page">
    <p><a href="${pageContext.request.contextPath}/adminMembers.do">회원 목록</a></p>
    <h1>회원 상세</h1>
    <% if (request.getAttribute("memberActionNotice") != null) { %>
    <p class="notice" role="status"><%= text((String) request.getAttribute("memberActionNotice")) %></p>
    <% } %>
    <% if (request.getAttribute("memberActionError") != null) { %>
    <p class="error" role="alert"><%= text((String) request.getAttribute("memberActionError")) %></p>
    <% } %>
    <dl class="member-details">
        <dt>아이디</dt><dd><%= text(member.loginId()) %></dd>
        <dt>이름</dt><dd><%= text(member.name()) %></dd>
        <dt>닉네임</dt><dd><%= text(member.nickname()) %></dd>
        <dt>전화번호</dt><dd><%= member.phone() == null ? "—" : text(member.phone()) %></dd>
        <dt>이메일</dt><dd><%= text(member.email()) %></dd>
        <dt>상태</dt><dd><%= member.statusLabel() %></dd>
        <dt>가입일</dt><dd><%= text(member.joinedAt()) %></dd>
    </dl>
    <div class="actions">
        <% if (Boolean.TRUE.equals(request.getAttribute("showMemberHistory"))) { %>
        <a class="button button-secondary" href="${pageContext.request.contextPath}/adminModerationHistory.do?memberId=<%= member.id() %>">조치 이력 보기</a>
        <% } %>
        <a class="button button-secondary" href="<%= text(confirmPath + statusAction.value()) %>"><%= statusAction.label() %></a>
        <a class="button button-danger" href="<%= text(confirmPath + Action.WITHDRAW.value()) %>">탈퇴 처리</a>
    </div>
</main>
</body>
</html>
