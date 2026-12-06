<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="java.util.List,booklog.reading.ReadingContentDAO.Note" %>
<%@ include file="readingUi.jspf" %>
<%
    List<?> dailyNotes = (List<?>) request.getAttribute("finalDailyNotes");
    boolean unavailable = Boolean.TRUE.equals(request.getAttribute("finalDailyNotesUnavailable"));
%>
<section class="reading-context" aria-labelledby="final-daily-heading">
    <h2 id="final-daily-heading">이 회독의 날짜별 독후감</h2>
    <% if (unavailable) { %>
    <p role="alert">날짜별 독후감을 불러오지 못했습니다. 다시 시도해 주세요.</p>
    <% } else if (dailyNotes == null || dailyNotes.isEmpty()) { %>
    <p>이 회독에 작성한 독후감이 없습니다.</p>
    <% } else {
        for (Object item : dailyNotes) {
            Note note = (Note) item;
    %>
    <article class="reading-context-note">
        <h3><time datetime="<%= note.recordOn() %>"><%= note.recordOn() %></time> · <%= note.visibilityLabel() %></h3>
        <p class="reading-body"><%= text(note.body()) %></p>
    </article>
    <%  }
    } %>
</section>
