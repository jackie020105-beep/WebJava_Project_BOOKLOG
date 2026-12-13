<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="java.util.List,booklog.shelf.vo.ShelfDetail" %>
<%
    ShelfDetail detail = (ShelfDetail) request.getAttribute("shelfDetail");
    ShelfDetail.Round round = (ShelfDetail.Round) request.getAttribute("selectedRound");
    @SuppressWarnings("unchecked")
    List<ShelfDetail.Segment> segments =
            (List<ShelfDetail.Segment>) request.getAttribute("readingSegments");
    int lastSegment = segments.isEmpty() ? 0 : segments.getLast().number();
    String state = round.readStatus();
%>
<div class="round-edit">
    <% if (request.getAttribute("roundSaveNotice") != null) { %>
    <p class="notice" role="status">${requestScope.roundSaveNotice}</p>
    <% } %>
    <% if (request.getAttribute("roundEditError") != null) { %>
    <p class="error" role="alert">${requestScope.roundEditError}</p>
    <% } %>
    <dl>
        <dt>독서 상태</dt>
        <dd><%= round.statusLabel() %></dd>
        <dt>읽기 시작일</dt>
        <dd><%= round.startedOn() == null ? "미등록" : round.startedOn() %></dd>
        <dt>완독일</dt>
        <dd><%= round.finishedOn() == null ? "미등록" : round.finishedOn() %></dd>
    </dl>
    <h3>독서 구간</h3>
    <% if (segments.isEmpty()) { %>
    <p class="hint">기록된 독서 구간이 없어요.</p>
    <% } else { %>
    <ol class="reading-segments">
        <% for (ShelfDetail.Segment segment : segments) { %>
        <li><time><%= segment.startedOn() %></time> ~
            <% if (segment.endedOn() == null) { %><strong>진행 중</strong>
            <% } else { %><time><%= segment.endedOn() %></time><% } %>
        </li>
        <% } %>
    </ol>
    <% } %>
    <% if (detail.canStartNextRound(round.roundId())) { %>
    <div class="actions">
        <a class="button button-secondary" href="${pageContext.request.contextPath}/readingRoundStart.do?shelfId=<%= detail.shelfId() %>&amp;roundId=<%= round.roundId() %>">새 회독 시작</a>
    </div>
    <% } else if ("TO_READ".equals(state) || "PAUSED".equals(state) || "READING".equals(state)) { %>
    <form method="post" action="${pageContext.request.contextPath}/readingRoundUpdate.do">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        <input type="hidden" name="shelfId" value="<%= detail.shelfId() %>">
        <input type="hidden" name="roundId" value="<%= round.roundId() %>">
        <input type="hidden" name="segment" value="<%= lastSegment %>">
        <div class="actions">
            <% if ("TO_READ".equals(state)) { %>
            <button class="button" name="action" value="START" type="submit">읽기 시작</button>
            <% } else if ("PAUSED".equals(state)) { %>
            <button class="button" name="action" value="RESUME" type="submit">다시 읽기 시작</button>
            <% } else { %>
            <button class="button button-secondary" name="action" value="PAUSE" type="submit">중지</button>
            <button class="button" name="action" value="COMPLETE" type="submit">완독</button>
            <% } %>
        </div>
    </form>
    <% } %>
</div>
