<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="java.util.List,java.util.Map,booklog.quote.QuoteDAO.Quote" %>
<%@ page import="java.net.URLEncoder,java.nio.charset.StandardCharsets" %>
<%@ include file="../reading/readingUi.jspf" %>
<%
    List<?> items = (List<?>) request.getAttribute("quoteItems");
    Map<?, ?> titles = (Map<?, ?>) request.getAttribute("quoteTitles");
    String back = (String) request.getAttribute("quoteReturn");
    String tab = (String) request.getAttribute("quotesTab");
    Map<?, ?> featuredReasons = (Map<?, ?>) request.getAttribute("featuredReasons");
    String reportReturn = back == null ? "" : "&amp;returnTo=" + URLEncoder.encode(back, StandardCharsets.UTF_8);
    String empty = "featured".equals(tab) ? "이 날짜에 추천한 글귀가 없습니다."
            : "saved".equals(tab) ? "저장한 글귀가 없습니다."
            : "mine".equals(tab) ? "작성한 글귀가 없습니다."
            : "trending".equals(request.getAttribute("rankingBy")) ? "급상승 글귀가 없습니다."
            : "rank".equals(tab) ? "해당 기간에 집계된 글귀가 없습니다." : "등록된 글귀가 없습니다.";
    boolean forBook = Boolean.TRUE.equals(request.getAttribute("quotesForBook"));
    Long shelfId = (Long) request.getAttribute("quoteShelfId");
    if (forBook) {
%>
<section id="book-quotes" style="margin-top: 24px">
    <h2>이 책의 글귀</h2>
    <% if (shelfId != null) { %>
    <p><a class="button button-secondary" href="${pageContext.request.contextPath}/quoteEdit.do?shelfId=<%= shelfId %>">글귀 등록</a></p>
    <% } } %>
    <% if (Boolean.TRUE.equals(request.getAttribute("quotesUnavailable"))) { %>
    <p class="error" role="alert">글귀를 불러오지 못했습니다. 다시 시도해 주세요.</p>
    <% } else if (items == null || items.isEmpty()) { %>
    <p class="intro"><%= empty %></p>
    <% } else { %>
    <div class="quote-grid" style="display:grid;gap:16px;margin-block:18px">
    <% for (Object item : items) {
           Quote quote = (Quote) item;
           String title = String.valueOf(titles.get(quote.bookTitle()));
    %>
        <article class="reading-context quote-card" data-quote-id="<%= quote.id() %>" style="margin-top:0">
            <% if (quote.rank() > 0) { %><h3><%= quote.rank() %>위</h3><% } %>
            <form action="${pageContext.request.contextPath}/quoteOpen.do" method="post">
                <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                <input type="hidden" name="postId" value="<%= quote.id() %>">
                <button type="submit" class="nav-button reading-body" style="text-align:left;color:var(--text)"><%= text(quote.body()) %></button>
            </form>
            <p class="intro"><%= text(title) %> · <%= text(quote.author()) %><%= quote.pageNo() == null ? "" : " · " + quote.pageNo() + "쪽" %></p>
            <% if (featuredReasons != null && featuredReasons.get(quote.id()) != null) { %>
            <p class="reading-body"><strong>추천 이유</strong> <%= text((String) featuredReasons.get(quote.id())) %></p>
            <% } %>
            <p class="intro">조회 <%= quote.views() %> · 좋아요 <%= quote.likes() %></p>
            <div class="actions">
            <% for (String kind : List.of("like", "save")) {
                   boolean selected = "like".equals(kind) ? quote.liked() : quote.saved();
                   String action = "like".equals(kind) ? (selected ? "좋아요 취소" : "좋아요") : (selected ? "저장됨 · 해제" : "저장");
            %>
                <form action="${pageContext.request.contextPath}/quoteReaction.do" method="post">
                    <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                    <input type="hidden" name="postId" value="<%= quote.id() %>">
                    <input type="hidden" name="kind" value="<%= kind %>">
                    <input type="hidden" name="enabled" value="<%= !selected %>">
                    <input type="hidden" name="returnTo" value="<%= text(back) %>">
                    <button type="submit" class="button<%= selected ? "" : " button-secondary" %>" aria-pressed="<%= selected %>"><%= action %></button>
                </form>
            <% } %>
                <a href="${pageContext.request.contextPath}<%= text(quote.bookPath()) %>">책 정보</a>
                <% if (quote.own()) { %>
                <a href="${pageContext.request.contextPath}/quoteEdit.do?postId=<%= quote.id() %>">수정</a>
                <% } else { %>
                <a href="${pageContext.request.contextPath}/report.do?postId=<%= quote.id() %><%= reportReturn %>">신고</a>
                <% } %>
            </div>
        </article>
    <% } %>
    </div>
    <% } %>
<% if (forBook) { %></section><% } %>
