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
    ShelfDetail.Round selected = (ShelfDetail.Round) request.getAttribute("selectedRound");
    boolean allowed = Boolean.TRUE.equals(request.getAttribute("roundStartAllowed"));
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>새 회독 시작 | BOOKLOG</title>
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
    <section class="confirmation-panel" aria-labelledby="start-title">
        <h1 id="start-title">다음 회독을 시작할까요?</h1>
        <p class="intro"><%= escapeHtml(detail.book().title()) %> · <%= selected.roundNo() %>회독</p>
        <% if (allowed) { %>
            <p class="notice"><%= selected.roundNo() + 1 %>회독을 ‘읽기 전’ 상태로 만들어요. 이전 회독의 기록은 그대로 남아요.</p>
        <% } %>
        <p class="error" role="alert">${requestScope.roundStartError}</p>
        <form method="post" action="${pageContext.request.contextPath}/readingRoundCreate.do">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <input type="hidden" name="shelfId" value="<%= detail.shelfId() %>">
            <input type="hidden" name="roundId" value="<%= selected.roundId() %>">
            <div class="actions">
                <a class="button button-secondary" href="${pageContext.request.contextPath}/myLibraryDetail.do?shelfId=<%= detail.shelfId() %>&amp;roundId=<%= selected.roundId() %>">취소</a>
                <button class="button" type="submit" <%= allowed ? "" : "disabled" %>>시작하기</button>
            </div>
        </form>
    </section>
</main>
<footer class="site-footer"><p>BOOKLOG · 책과 생각이 쌓이는 곳</p></footer>
</body>
</html>
