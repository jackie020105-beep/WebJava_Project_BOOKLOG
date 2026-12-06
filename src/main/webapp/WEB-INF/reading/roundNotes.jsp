<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="java.util.List,booklog.shelf.vo.ShelfDetail,booklog.reading.ReadingContentDAO.Note" %>
<%@ include file="readingUi.jspf" %>
<%
    ShelfDetail detail = (ShelfDetail) request.getAttribute("shelfDetail");
    ShelfDetail.Round round = (ShelfDetail.Round) request.getAttribute("selectedRound");
    List<?> items = (List<?>) request.getAttribute("readingNotes");
    boolean unavailable = Boolean.TRUE.equals(request.getAttribute("readingNotesUnavailable"));
    List<Note> notes = items == null ? List.of() : items.stream().map(Note.class::cast).toList();
    Note finalNote = notes.stream().filter(note -> "FINAL".equals(note.kind())).findFirst().orElse(null);
    List<Note> daily = notes.stream().filter(note -> "DAILY".equals(note.kind())).toList();
    String edit = request.getContextPath() + "/readingNoteEdit.do?shelfId=" + detail.shelfId()
            + "&amp;roundId=" + round.roundId() + "&amp;kind=";
%>
<% if (unavailable) { %>
<p class="error" role="alert">독후감을 불러오지 못했습니다. 다시 시도해 주세요.</p>
<% } else { %>
<% if (Boolean.TRUE.equals(request.getAttribute("readingNoteSaved"))) { %>
<p class="notice" role="status">독후감을 저장했습니다.</p>
<% } %>
<section class="detail-card" style="margin-top: 24px">
    <h2>최종 독후감</h2>
    <% if (finalNote != null) { %>
    <p><%= text(excerpt(finalNote.body())) %> · <%= finalNote.visibilityLabel() %>
       <a href="${pageContext.request.contextPath}/myReadingNote.do?postId=<%= finalNote.id() %>">읽기</a></p>
    <p>이 회독은 이미 최종 독후감을 작성했어요. 읽기에서 확인하고 수정할 수 있어요.</p>
    <% } else if (!round.readStatus().equals("COMPLETED")) { %>
    <p>완독 후 최종 독후감을 작성할 수 있습니다.</p>
    <% } %>
    <div class="actions">
        <% if (finalNote == null && round.readStatus().equals("COMPLETED")) { %>
        <a class="button" href="<%= edit %>FINAL">최종 독후감 쓰기</a>
        <% } else { %>
        <button class="button" type="button" disabled>최종 독후감 쓰기</button>
        <% } %>
    </div>
</section>
<section class="detail-card" style="margin-top: 24px">
    <h2>날짜별 독후감</h2>
    <% if (daily.isEmpty()) { %><p>이 회독에 작성한 독후감이 없습니다.</p><% } %>
    <% for (Note note : daily) { %>
    <p><%= note.recordOn() %> · <%= text(excerpt(note.body())) %> · <%= note.visibilityLabel() %>
       <a href="${pageContext.request.contextPath}/myReadingNote.do?postId=<%= note.id() %>">읽기</a></p>
    <% } %>
    <div class="actions">
        <a class="button" href="<%= edit %>DAILY">날짜별 독후감 쓰기</a>
    </div>
</section>
<% } %>
