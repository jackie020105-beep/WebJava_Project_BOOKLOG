<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ include file="../reading/readingUi.jspf" %>
<%
    String tab = (String) request.getAttribute("quotesTab");
    String ranking = (String) request.getAttribute("rankingBy");
    boolean featured = "featured".equals(tab);
    String heading = featured ? "추천 글귀" : "saved".equals(tab) ? "저장한 글귀"
            : "rank".equals(tab) ? "글귀 순위" : "글귀";
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><%= heading %> | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css?v=quotes">
    <% if ("rank".equals(tab)) { %><meta http-equiv="refresh" content="${requestScope.rankingRefreshSeconds}"><% } %>
</head>
<body>
<%@ include file="../book/bookRequestHeader.jspf" %>
<main class="page">
    <h1><%= heading %></h1>
    <%@ include file="../moderation/submitted.jspf" %>
    <nav class="actions quote-tabs" aria-label="글귀 메뉴">
        <a class="button button-secondary" href="${pageContext.request.contextPath}/quotes.do" <%= "all".equals(tab) ? "aria-current=\"page\"" : "" %>>최신순 전체 보기</a>
        <a class="button button-secondary" href="${pageContext.request.contextPath}/quotes.do?filter=mine" <%= "mine".equals(tab) ? "aria-current=\"page\"" : "" %>>내가 쓴 글귀</a>
        <a class="button button-secondary" href="${pageContext.request.contextPath}/savedQuotes.do" <%= "saved".equals(tab) ? "aria-current=\"page\"" : "" %>>저장한 글귀</a>
        <a class="button button-secondary" href="${pageContext.request.contextPath}/quoteRanking.do" <%= "rank".equals(tab) ? "aria-current=\"page\"" : "" %>>글귀 순위</a>
        <a class="button button-secondary" href="${pageContext.request.contextPath}/featuredQuotes.do" <%= featured ? "aria-current=\"page\"" : "" %>>추천 글귀</a>
        <a class="button" href="${pageContext.request.contextPath}/quoteEdit.do">글귀 등록</a>
    </nav>
    <% if (featured) { %>
    <form class="actions" action="${pageContext.request.contextPath}/featuredQuotes.do" method="get">
        <label>추천 날짜 <input type="date" name="date" value="<%= text((String) request.getAttribute("featuredDate")) %>"
                max="<%= text((String) request.getAttribute("featuredToday")) %>" required></label>
        <button class="button button-secondary" type="submit">보기</button>
    </form>
    <% } %>
    <% if ("rank".equals(tab)) { %>
    <nav class="actions quote-tabs" aria-label="순위 기준">
        <% String[] names = {"views", "likes", "trending"};
           String[] labels = {"오늘 조회수", "오늘 좋아요", "급상승"};
           for (int i=0;i<names.length;i++) { %>
        <a class="button button-secondary" <%= names[i].equals(ranking) ? "aria-current=\"page\"" : "" %>
           href="${pageContext.request.contextPath}/quoteRanking.do?by=<%= names[i] %>"><%= labels[i] %></a>
        <% } %>
    </nav>
    <p class="intro">KST ${requestScope.rankingTime} · 10분 단위 집계 · 10위 동점까지 표시</p>
    <% if ("trending".equals(ranking)) { %>
    <p class="intro">최근 1시간과 직전 1시간의 점수 차이로 조회합니다. 점수는 조회수 + 좋아요 × 10입니다.</p>
    <% } } %>
    <jsp:include page="cards.jsp" />
</main>
</body>
</html>
