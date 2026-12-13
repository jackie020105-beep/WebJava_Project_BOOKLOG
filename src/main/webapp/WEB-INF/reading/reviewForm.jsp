<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.reading.ReadingContentController.ReviewForm,booklog.reading.ReadingContentDAO.Review,booklog.shelf.vo.ShelfDetail.Round" %>
<%@ include file="readingUi.jspf" %>
<%
    ReviewForm form = (ReviewForm) request.getAttribute("reviewForm");
    Round round = (Round) request.getAttribute("selectedRound");
    String roundQuery = round == null ? "" : "&amp;roundId=" + round.roundId();
    String error = (String) request.getAttribute("readingError");
%>
<section id="review-rating" class="reading-context">
<% if (form == null) { %>
    <h2>리뷰·별점</h2>
    <p role="alert">리뷰·별점을 불러오지 못했습니다. 다시 시도해 주세요.</p>
<% } else {
    Review saved = form.saved();
%>
    <h2>리뷰·별점</h2>
    <% if (error != null) { %><p class="error" role="alert"><%= text(error) %></p><% } %>
    <% if (Boolean.TRUE.equals(request.getAttribute("readingReviewSaved"))) { %>
    <p class="notice" role="status">리뷰·별점을 저장했습니다.</p>
    <% } %>
    <form class="reading-form" method="post" action="${pageContext.request.contextPath}/reviewSave.do">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        <input type="hidden" name="shelfId" value="<%= saved.shelfId() %>">
        <% if (round != null) { %>
        <input type="hidden" name="roundId" value="<%= round.roundId() %>">
        <% } %>
        <fieldset class="field">
            <legend>별점</legend>
            <div class="rating-stars">
                <% for (int score = 1; score <= 5; score++) { %>
                <label class="rating-star">
                    <input type="radio" name="score" value="<%= score %>" aria-label="<%= score %>점"
                           <%= Integer.toString(score).equals(form.score()) ? "checked" : "" %>>
                    <span aria-hidden="true"><span class="empty">☆</span><span class="filled">★</span></span>
                </label>
                <% } %>
                <label class="rating-clear">
                    <input type="radio" name="score" value="" <%= form.score().isEmpty() ? "checked" : "" %>>
                    <span>선택 지우기</span>
                </label>
            </div>
            <small>별점과 리뷰는 현재 닉네임으로 공개됩니다.</small>
        </fieldset>
        <% if (saved.canWriteReview()) { %>
        <div class="field">
            <label for="review-body">공개 리뷰</label>
            <textarea class="control" id="review-body" name="body" maxlength="1000"><%= text(form.body()) %></textarea>
        </div>
        <% } else { %>
        <p class="hint">이 책을 한 번 완독하면 리뷰를 작성할 수 있어요.</p>
        <% if (saved.body() != null) { %>
        <p><strong>기존 공개 리뷰</strong></p>
        <p class="existing-review"><%= text(saved.body()) %></p>
        <% } %>
        <% } %>
        <div class="actions">
            <a class="button button-secondary" href="${pageContext.request.contextPath}/myLibraryDetail.do?shelfId=<%= saved.shelfId() %><%= roundQuery %>#review-rating">되돌리기</a>
            <button class="button" type="submit"><%= saved.canWriteReview() ? "리뷰·별점 저장" : "별점 저장" %></button>
        </div>
    </form>
    <div class="actions">
        <% if (saved.body() != null) { %>
        <a class="button button-danger" href="${pageContext.request.contextPath}/readingDelete.do?kind=review&amp;id=<%= saved.shelfId() %><%= roundQuery %>">리뷰 삭제</a>
        <% } %>
        <% if (saved.score() != null) { %>
        <a class="button button-danger" href="${pageContext.request.contextPath}/readingDelete.do?kind=rating&amp;id=<%= saved.shelfId() %><%= roundQuery %>">별점 삭제</a>
        <% } %>
    </div>
<% } %>
</section>
