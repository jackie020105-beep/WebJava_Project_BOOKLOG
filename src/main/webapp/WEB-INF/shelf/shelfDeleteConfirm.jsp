<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.shelf.vo.ShelfDetail" %>
<%!
    private String escapeHtml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
%>
<%
    ShelfDetail detail = (ShelfDetail) request.getAttribute("shelfDetail");
    Long roundId = (Long) request.getAttribute("shelfDeleteRoundId");
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>서재 도서 삭제 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<header class="site-header">
    <div class="site-bar">
        <a class="brand" href="${pageContext.request.contextPath}/myLibrary.do">BOOKLOG</a>
        <nav class="site-nav" aria-label="주 메뉴">
            <a href="${pageContext.request.contextPath}/myLibrary.do">내 서재</a>
            <a href="${pageContext.request.contextPath}/bookSearch.do">도서 찾기</a>
            <a href="${pageContext.request.contextPath}/publicReadingNotes.do">공개 독후감</a>
            <a href="${pageContext.request.contextPath}/quotes.do">글귀</a>
            <a href="${pageContext.request.contextPath}/savedQuotes.do">저장한 글귀</a>
            <a href="${pageContext.request.contextPath}/myProfile.do">내 정보</a>
            <form method="post" action="${pageContext.request.contextPath}/logout.do">
                <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                <button class="nav-button" type="submit">로그아웃</button>
            </form>
        </nav>
    </div>
</header>
<main class="confirmation-page">
    <section class="confirmation-panel" aria-labelledby="delete-title">
        <h1 id="delete-title">이 책을 서재에서 삭제할까요?</h1>
        <div class="notice">
            <strong><%= escapeHtml(detail.book().title()) %></strong>
            이 책의 내 회독·독후감·리뷰·별점 기록도 함께 삭제돼요. 공통 도서와 다른 회원의 기록은 유지돼요.
            공통 도서와 다른 회원의 기록은 유지돼요.
        </div>
        <p class="error" role="alert">${requestScope.shelfDeleteError}</p>
        <form method="post" action="${pageContext.request.contextPath}/myLibraryDeleteProcess.do">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <input type="hidden" name="shelfId" value="<%= detail.shelfId() %>">
            <% if (roundId != null) { %>
                <input type="hidden" name="roundId" value="<%= roundId %>">
            <% } %>
            <div class="actions">
                <a class="button button-secondary" href="${pageContext.request.contextPath}/myLibraryDetail.do?shelfId=<%= detail.shelfId() %><%= roundId == null ? "" : "&amp;roundId=" + roundId %>">취소</a>
                <button class="button button-danger" type="submit">삭제하기</button>
            </div>
        </form>
    </section>
</main>
</body>
</html>
