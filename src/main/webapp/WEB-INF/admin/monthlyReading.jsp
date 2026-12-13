<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.admin.MonthlyReadingDAO.Panel,booklog.admin.MonthlyReadingDAO.Candidate" %>
<%@ include file="../reading/readingUi.jspf" %>
<%
    Panel panel = (Panel) request.getAttribute("monthlyReadingPanel");
    String targetMonth = (String) request.getAttribute("monthlyReadingMonth");
    String maxMonth = (String) request.getAttribute("monthlyReadingMaxMonth");
    int pageNumber = (Integer) request.getAttribute("monthlyReadingPage");
    boolean review = Boolean.TRUE.equals(request.getAttribute("monthlyReadingReview"));
    boolean publish = Boolean.TRUE.equals(request.getAttribute("monthlyReadingPublish"));
    String notice = (String) request.getAttribute("monthlyReadingNotice");
    String error = (String) request.getAttribute("monthlyReadingError");
    var selection = panel == null ? null : panel.selection();
    boolean active = selection != null && selection.active();
    String paging = request.getContextPath() + "/adminMonthlyReading.do?month=" + targetMonth + "&page=";
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>월별 독후감 선정 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<%@ include file="header.jspf" %>
<main class="page">
    <h1>월별 독후감 선정</h1>
    <p>한국시간 기준 전월의 공개 독후감을 1~4일에 선정하고 5일에 발표합니다.</p>
    <% if (notice != null) { %><p class="notice" role="status"><%= text(notice) %></p><% } %>
    <% if (error != null) { %><p class="error" role="alert"><%= text(error) %></p><% } %>
    <form class="actions" method="get" action="${pageContext.request.contextPath}/adminMonthlyReading.do">
        <label for="target-month">대상 월</label>
        <input class="control" id="target-month" type="month" name="month" value="<%= targetMonth %>" max="<%= maxMonth %>" required>
        <button class="button button-secondary" type="submit">조회</button>
    </form>
    <% if (panel == null) { %>
    <p class="error" role="alert">목록을 불러오지 못했습니다. 다시 시도해 주세요.</p>
    <a class="button button-secondary" href="<%= text(paging + pageNumber) %>">다시 시도</a>
    <% } else { %>
    <section class="reading-context" aria-labelledby="monthly-selection">
        <h2 id="monthly-selection">선정 내역</h2>
        <% if (selection == null) { %>
        <p>선정된 독후감이 없습니다.</p>
        <% } else { %>
        <article data-feature-id="<%= selection.id() %>">
            <% if (selection.canceled()) { %><p>선정 취소</p>
            <% } else if (selection.postId() == null) { %><p>게시물 삭제</p>
            <% } else if (!selection.visible()) { %><p>비공개 또는 숨김</p>
            <% } else { %><p>독후감 #<%= selection.postId() %></p><% } %>
            <p><strong>선정 이유</strong> <%= text(selection.reason()) %></p>
            <p><%= selection.published() ? "발표일 " + text(selection.publishedOn()) : "발표 전" %></p>
            <% if (active && publish && selection.visible() && !selection.published()) { %>
            <form method="post" action="${pageContext.request.contextPath}/adminMonthlyReadingChange.do">
                <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                <input type="hidden" name="month" value="<%= targetMonth %>">
                <input type="hidden" name="featureId" value="<%= selection.id() %>">
                <button class="button" name="action" value="PUBLISH" type="submit">선정작 발표</button>
            </form>
            <% } %>
            <% if (active) { %>
            <form class="field-grid" method="post" action="${pageContext.request.contextPath}/adminMonthlyReadingChange.do">
                <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                <input type="hidden" name="month" value="<%= targetMonth %>">
                <input type="hidden" name="featureId" value="<%= selection.id() %>">
                <div class="field field-wide">
                    <label for="cancel-reason">취소 이유</label>
                    <input class="control" id="cancel-reason" name="reason" maxlength="1000" required>
                </div>
                <button class="button button-secondary" name="action" value="CANCEL" type="submit">선정 취소</button>
            </form>
            <% } %>
        </article>
        <% } %>
    </section>
    <% if (review) { %>
    <section aria-labelledby="monthly-candidates">
        <h2 id="monthly-candidates">공개 독후감 후보</h2>
        <% if (panel.candidates().isEmpty()) { %><p>이 페이지에 공개 독후감 후보가 없습니다.</p><% } %>
        <% for (Candidate post : panel.candidates()) { %>
        <article class="reading-context" data-candidate-id="<%= post.postId() %>">
            <h3><%= text(post.title()) %> 독후감</h3>
            <p class="hint"><%= "DAILY".equals(post.kind()) ? "날짜별 독후감" : "최종 독후감" %> ·
                 <%= text(post.author()) %> · <%= text(post.created()) %></p>
            <details>
                <summary>독후감 본문 보기</summary>
                <p style="white-space: pre-wrap; overflow-wrap: anywhere"><%= text(post.body()) %></p>
            </details>
            <% if (!active) { %>
            <form class="field-grid" method="post" action="${pageContext.request.contextPath}/adminMonthlyReadingChange.do">
                <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                <input type="hidden" name="month" value="<%= targetMonth %>">
                <input type="hidden" name="postId" value="<%= post.postId() %>">
                <div class="field field-wide">
                    <label for="reason-<%= post.postId() %>">선정 이유</label>
                    <input class="control" id="reason-<%= post.postId() %>" name="reason" maxlength="1000" required>
                </div>
                <button class="button" name="action" value="SELECT" type="submit">선정</button>
            </form>
            <% } %>
        </article>
        <% } %>
        <% if (pageNumber > 1 || panel.hasNext()) { %>
        <nav class="actions" aria-label="선정 후보 페이지">
            <% if (pageNumber > 1) { %><a href="<%= text(paging + (pageNumber - 1)) %>">이전</a><% } %>
            <span aria-current="page"><%= pageNumber %></span>
            <% if (panel.hasNext()) { %><a href="<%= text(paging + (pageNumber + 1L)) %>">다음</a><% } %>
        </nav>
        <% } %>
    </section>
    <% } %>
    <% } %>
</main>
</body>
</html>
