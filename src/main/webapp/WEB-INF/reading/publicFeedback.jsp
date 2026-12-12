<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.reading.ReadingContentDAO.PublicContent,booklog.reading.ReadingContentDAO.PublicPost,booklog.reading.ReadingContentDAO.PublicRating" %>
<%@ include file="readingUi.jspf" %>
<%
    PublicContent content = (PublicContent) request.getAttribute("publicReadingContent");
%>
<% if (content != null) { %>
<section id="book-reviews" style="margin-top: 24px">
    <%@ include file="../moderation/submitted.jspf" %>
    <h2>리뷰·별점</h2>
    <% var average = content.average(); %>
    <p>평균 별점 <%= average == null ? "미등록" : average.toPlainString() %>
       · 평가 <%= content.ratings().size() %>명</p>
    <% if (content.shelfId() != null) { %>
    <a class="button button-secondary" href="${pageContext.request.contextPath}/myLibraryDetail.do?shelfId=<%= content.shelfId() %>#review-rating">내 서재에서 리뷰·별점 남기기</a>
    <% } %>
    <% if (!content.ratings().isEmpty()) { %>
    <details>
        <summary>공개 별점 보기</summary>
        <ul>
            <% for (PublicRating rating : content.ratings()) { %>
            <li><%= text(rating.nickname()) %> · <%= rating.score() %>점</li>
            <% } %>
        </ul>
    </details>
    <% } %>
    <% if (content.posts().stream().noneMatch(post -> "REVIEW".equals(post.kind()))) { %>
    <p>등록된 리뷰가 없습니다.</p>
    <% } %>
    <% for (PublicPost post : content.posts()) { if (!"REVIEW".equals(post.kind())) { continue; } %>
    <article>
        <p><strong><%= text(post.author()) %></strong> · <%= text(post.created()) %></p>
        <p style="white-space: pre-wrap; overflow-wrap: anywhere"><%= text(post.body()) %></p>
        <a href="${pageContext.request.contextPath}/report.do?postId=<%= post.id() %>">신고</a>
    </article>
    <% } %>
</section>
<section style="margin-top: 24px">
    <h2>공개 독후감</h2>
    <% if (content.posts().stream().allMatch(post -> "REVIEW".equals(post.kind()))) { %>
    <p>공개된 독후감이 없습니다.</p>
    <% } %>
    <% for (PublicPost post : content.posts()) { if ("REVIEW".equals(post.kind())) { continue; } %>
    <p><a href="${pageContext.request.contextPath}/publicReadingNote.do?postId=<%= post.id() %>"><%= text(post.body()) %></a>
       · <%= text(post.author()) %> · <%= text(post.created()) %></p>
    <% } %>
</section>
<% } else if (Boolean.TRUE.equals(request.getAttribute("publicReadingUnavailable"))) { %>
<p class="error" role="alert">리뷰·별점과 공개 독후감을 불러오지 못했습니다.</p>
<% } %>
