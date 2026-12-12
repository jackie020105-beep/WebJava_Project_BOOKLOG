<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.reading.ReadingContentDAO.Note,booklog.reading.ReadingContentDAO.PublicNote,booklog.reading.ReadingContentDAO.Round" %>
<%@ include file="readingUi.jspf" %>
<%
    Note own = (Note) request.getAttribute("ownReadingNote");
    Round round = (Round) request.getAttribute("ownReadingRound");
    PublicNote shared = (PublicNote) request.getAttribute("publicReadingNote");
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>독후감 상세 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css?v=reading-75">
    <style>.reading-form { max-width: 720px; } .reading-body { white-space: pre-wrap; overflow-wrap: anywhere; } .reading-form textarea { min-height: 170px; }</style>
</head>
<body>
<%@ include file="../book/bookRequestHeader.jspf" %>
<main class="page">
    <h1><%= own == null ? "공개 독후감 상세" : "내 독후감 상세" %></h1>
    <% if (own != null) { %>
    <p><%= text(round.title()) %> · <%= round.number() %>회독</p>
    <p><%= "DAILY".equals(own.kind()) ? "날짜별 독후감" : "최종 독후감" %> · <%= own.visibilityLabel() %>
       <%= own.recordOn() == null ? "" : " · " + own.recordOn() %></p>
    <p class="reading-body"><%= text(own.body()) %></p>
    <div class="actions">
        <a class="button button-secondary" href="${pageContext.request.contextPath}/myLibraryDetail.do?shelfId=<%= own.shelfId() %>&amp;roundId=<%= own.roundId() %>">내 서재 상세</a>
        <a class="button" href="${pageContext.request.contextPath}/readingNoteEdit.do?postId=<%= own.id() %>">독후감 수정</a>
    </div>
    <% if ("FINAL".equals(own.kind())) { %>
    <jsp:include page="finalDailyNotes.jsp" />
    <% } %>
    <% } else { %>
    <%@ include file="../moderation/submitted.jspf" %>
    <p><%= "DAILY".equals(shared.post().kind()) ? "날짜별 독후감" : "최종 독후감" %> ·
       <%= text(shared.post().author()) %> · <%= text(shared.post().created()) %></p>
    <p class="reading-body"><%= text(shared.post().body()) %></p>
    <p>조회 <%= shared.views() %> · 좋아요 <%= shared.likes() %></p>
    <div class="actions">
    <form method="post" action="${pageContext.request.contextPath}/publicReadingNoteLike.do">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        <input type="hidden" name="postId" value="<%= shared.post().id() %>">
        <input type="hidden" name="enabled" value="<%= !shared.liked() %>">
        <button class="button<%= shared.liked() ? "" : " button-secondary" %>" type="submit" aria-pressed="<%= shared.liked() %>">
            <%= shared.liked() ? "좋아요 취소" : "좋아요" %>
        </button>
    </form>
    <a class="button button-secondary" href="${pageContext.request.contextPath}<%= text(shared.publicPath()) %>">
        <%= shared.bookTitle() == null ? "공개 도서 보기" : text(shared.bookTitle()) %>
    </a>
    <a href="${pageContext.request.contextPath}/report.do?postId=<%= shared.post().id() %>">신고</a>
    </div>
    <p><a href="${pageContext.request.contextPath}/publicReadingNotes.do">독후감 전체 보기</a></p>
    <% } %>
</main>
</body>
</html>
