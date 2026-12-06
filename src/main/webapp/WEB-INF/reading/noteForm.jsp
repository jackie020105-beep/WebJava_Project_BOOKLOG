<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.reading.ReadingContentController.NoteForm" %>
<%@ include file="readingUi.jspf" %>
<%
    NoteForm form = (NoteForm) request.getAttribute("readingNoteForm");
    boolean daily = "DAILY".equals(form.kind());
    String error = (String) request.getAttribute("readingError");
    String shelf = request.getContextPath() + "/myLibraryDetail.do?shelfId=" + form.round().shelfId()
            + "&amp;roundId=" + form.round().roundId();
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>독후감 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css?v=reading-75">
    <style>.reading-form { max-width: 720px; } .reading-body { white-space: pre-wrap; overflow-wrap: anywhere; } .reading-form textarea { min-height: 170px; }</style>
</head>
<body>
<%@ include file="../book/bookRequestHeader.jspf" %>
<main class="page">
    <h1><%= daily ? "날짜별 독후감" : "최종 독후감" %> <%= form.id() == null ? "쓰기" : "수정" %></h1>
    <p><%= text(form.round().title()) %> · <%= form.round().number() %>회독</p>
    <% if (error != null) { %><p class="error" role="alert"><%= text(error) %></p><% } %>
    <form class="reading-form" method="post" action="${pageContext.request.contextPath}/readingNoteSave.do">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        <% if (form.id() != null) { %>
        <input type="hidden" name="postId" value="<%= form.id() %>">
        <% } else { %>
        <input type="hidden" name="shelfId" value="<%= form.round().shelfId() %>">
        <input type="hidden" name="roundId" value="<%= form.round().roundId() %>">
        <input type="hidden" name="kind" value="<%= form.kind() %>">
        <% } %>
        <% if (daily) { %>
        <div class="field">
            <label for="record-on">기록 날짜</label>
            <input class="control" id="record-on" name="recordOn" type="date" required
                   max="${requestScope.readingToday}" value="<%= text(form.date()) %>">
        </div>
        <% } %>
        <div class="field">
            <label for="note-visibility">공개 방식</label>
            <select class="control" id="note-visibility" name="visibility">
                <option value="PRIVATE" <%= "PRIVATE".equals(form.visibility()) ? "selected" : "" %>>비공개</option>
                <option value="ANONYMOUS" <%= "ANONYMOUS".equals(form.visibility()) ? "selected" : "" %>>익명 공개</option>
                <option value="NICKNAME" <%= "NICKNAME".equals(form.visibility()) ? "selected" : "" %>>닉네임 공개</option>
            </select>
        </div>
        <div class="field">
            <label for="note-body">독후감 본문</label>
            <textarea class="control" id="note-body" name="body" required maxlength="5000"><%= text(form.body()) %></textarea>
        </div>
        <div class="actions">
            <a class="button button-secondary" href="<%= shelf %>">취소</a>
            <button class="button" type="submit">저장</button>
        </div>
    </form>
    <% if (!daily) { %>
    <jsp:include page="finalDailyNotes.jsp" />
    <% } %>
    <% if (form.id() != null) { %>
    <p><a class="button button-danger" href="${pageContext.request.contextPath}/readingDelete.do?kind=note&amp;id=<%= form.id() %>">독후감 삭제</a></p>
    <% } %>
</main>
</body>
</html>
