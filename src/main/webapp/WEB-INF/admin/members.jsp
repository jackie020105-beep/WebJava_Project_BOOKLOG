<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="java.net.URLEncoder,java.nio.charset.StandardCharsets,booklog.admin.AdminMembersDAO.Member,booklog.admin.AdminMembersDAO.MemberPage" %>
<%@ include file="../reading/readingUi.jspf" %>
<%
    MemberPage pageData = (MemberPage) request.getAttribute("memberPage");
    String query = (String) request.getAttribute("memberQuery");
    String field = (String) request.getAttribute("memberField");
    String listPath = request.getContextPath() + "/adminMembers.do?field=" + field
            + "&q=" + URLEncoder.encode(query, StandardCharsets.UTF_8) + "&page=";
    int current = pageData.page();
    int last = pageData.pageCount();
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>회원 목록 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <style>
        .member-search { display: flex; flex-wrap: wrap; gap: 12px; align-items: end; margin: 20px 0; }
        .member-search .query { min-width: min(100%, 12rem); flex: 1; }
        .member-table-wrap { overflow-x: auto; }
        .member-table { border-collapse: collapse; width: 100%; }
        .member-table th, .member-table td { padding: 12px; border-bottom: 1px solid var(--border); text-align: start; }
        .member-table th { white-space: nowrap; }
        .member-state { display: inline-block; padding: 4px 8px; border-radius: 4px; background: var(--soft); white-space: nowrap; }
        .member-state.suspended { color: var(--danger); }
        .member-pages { justify-content: center; }
    </style>
</head>
<body>
<%@ include file="header.jspf" %>
<main class="page">
    <h1>회원 목록</h1>
    <% if (request.getAttribute("memberActionNotice") != null) { %>
    <p class="notice" role="status"><%= text((String) request.getAttribute("memberActionNotice")) %></p>
    <% } %>
    <form action="${pageContext.request.contextPath}/adminMembers.do" method="get" class="member-search">
        <div class="field">
            <label for="member-field">검색 기준</label>
            <select class="control" name="field" id="member-field">
                <option value="id"<%= "id".equals(field) ? " selected" : "" %>>아이디</option>
                <option value="name"<%= "name".equals(field) ? " selected" : "" %>>이름</option>
            </select>
        </div>
        <div class="field query">
            <label for="member-query">검색어</label>
            <input class="control" name="q" id="member-query" type="search" maxlength="100" value="<%= text(query) %>">
        </div>
        <button class="button" type="submit">검색</button>
        <% if (!query.isEmpty()) { %>
        <a class="button button-secondary" href="${pageContext.request.contextPath}/adminMembers.do">초기화</a>
        <% } %>
    </form>
    <% if (pageData.total() == 0) { %>
    <p class="intro">등록된 일반 회원이 없습니다.</p>
    <% } else if (pageData.members().isEmpty()) { %>
    <p class="intro">조건에 맞는 회원이 없습니다.</p>
    <% } else { %>
    <p class="intro">회원 <%= pageData.matches() %>명</p>
    <div class="member-table-wrap">
        <table class="member-table" aria-label="일반 회원">
            <thead>
                <tr>
                    <th scope="col">아이디</th><th scope="col">이름</th><th scope="col">닉네임</th>
                    <th scope="col">전화번호</th><th scope="col">이메일</th><th scope="col">상태</th><th scope="col">가입일</th>
                </tr>
            </thead>
            <tbody>
                <% for (Member member : pageData.members()) { %>
                <tr>
                    <th scope="row"><a href="${pageContext.request.contextPath}/adminMember.do?memberId=<%= member.id() %>"><%= text(member.loginId()) %></a></th>
                    <td><%= text(member.name()) %></td>
                    <td><%= text(member.nickname()) %></td>
                    <td><%= member.phone() == null ? "—" : text(member.phone()) %></td>
                    <td><%= text(member.email()) %></td>
                    <td><span class="member-state<%= member.suspended() ? " suspended" : "" %>"><%= member.statusLabel() %></span></td>
                    <td><%= text(member.joinedAt()) %></td>
                </tr>
                <% } %>
            </tbody>
        </table>
    </div>
    <nav class="actions member-pages" aria-label="회원 목록 페이지">
        <% if (current > 1) { %>
        <a class="button button-secondary" href="<%= text(listPath + (current - 1)) %>">이전</a>
        <% } else { %>
        <button class="button" type="button" disabled>이전</button>
        <% } %>
        <% for (long number = Math.max(1L, (long) current - 2);
                number <= Math.min((long) last, (long) current + 2); number++) { %>
            <% if (number == current) { %>
            <span class="button" aria-current="page"><%= number %></span>
            <% } else { %>
            <a class="button button-secondary" href="<%= text(listPath + number) %>"><%= number %></a>
            <% } %>
        <% } %>
        <% if (current < last) { %>
        <a class="button button-secondary" href="<%= text(listPath + (current + 1)) %>">다음</a>
        <% } else { %>
        <button class="button" type="button" disabled>다음</button>
        <% } %>
    </nav>
    <% } %>
</main>
</body>
</html>
