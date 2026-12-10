<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.admin.AdminRequestsDAO.ReviewPage,booklog.admin.AdminRequestsDAO.Status" %>
<%!
    private static String escapeRequestValue(String value) {
        return value == null ? "—" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
%>
<%
    ReviewPage review = (ReviewPage) request.getAttribute("adminBookRequestReview");
    var detail = review.detail();
    var item = detail.item();
    var duplicate = review.duplicate();
    String error = (String) request.getAttribute("adminBookRequestError");
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>도서 등록 요청 검토 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<%@ include file="header.jspf" %>
<main class="page">
    <p class="intro"><a href="${pageContext.request.contextPath}/adminBookRequests.do">도서 등록 요청 목록</a></p>
    <h1>도서 등록 요청 검토</h1>
    <% if (error != null) { %>
    <p class="error" role="alert"><%= escapeRequestValue(error) %></p>
    <% } %>
    <section class="reading-context" aria-labelledby="request-title">
        <h2 id="request-title"><%= escapeRequestValue(item.title()) %></h2>
        <dl class="profile-list">
            <div class="profile-row"><dt>요청자</dt><dd><%= escapeRequestValue(item.requester()) %></dd></div>
            <div class="profile-row"><dt>제출일</dt><dd><%= escapeRequestValue(item.requestedAt()) %></dd></div>
            <div class="profile-row"><dt>저자</dt><dd><%= escapeRequestValue(detail.author()) %></dd></div>
            <div class="profile-row"><dt>출판사</dt><dd><%= escapeRequestValue(detail.publisher()) %></dd></div>
            <div class="profile-row"><dt>ISBN</dt><dd><%= escapeRequestValue(detail.isbn13()) %></dd></div>
            <div class="profile-row"><dt>처리 상태</dt><dd><%= item.status().label() %></dd></div>
        </dl>
        <div class="section-gap">
            <h3>등록 요청 사유</h3>
            <p class="reading-body"><%= escapeRequestValue(detail.reason()) %></p>
        </div>
        <% if (detail.coverFileId() != null) { %>
        <div class="section-gap">
            <h3>첨부 표지</h3>
            <a href="${pageContext.request.contextPath}/bookRequestCover.do?requestId=<%= item.id() %>">첨부 표지 보기</a>
        </div>
        <% } %>
    </section>

    <% if (item.status() == Status.PENDING) { %>
    <section class="reading-context" aria-labelledby="decision-heading">
        <h2 id="decision-heading">요청 처리</h2>
        <% if (duplicate != null) { %>
        <p class="notice">
            기존 등록 도서 <a href="${pageContext.request.contextPath}/adminBookEdit.do?bookId=<%= duplicate.id() %>"><%= escapeRequestValue(duplicate.title()) %></a>가 있습니다.
            승인하면 해당 도서를 요청자 서재에 연결합니다.
        </p>
        <% } %>
        <form method="post" action="${pageContext.request.contextPath}/adminBookRequestDecide.do">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <input type="hidden" name="requestId" value="<%= item.id() %>">
            <div class="field">
                <label for="reason">처리 사유</label>
                <textarea id="reason" name="reason" class="control" rows="4" aria-describedby="reason-hint"></textarea>
                <p id="reason-hint" class="hint">반려할 때는 요청자가 보완할 수 있도록 사유를 입력해 주세요.</p>
            </div>
            <div class="actions">
                <button class="button button-secondary" type="submit" name="decision" value="REJECTED">반려</button>
                <button class="button" type="submit" name="decision" value="APPROVED">승인</button>
            </div>
        </form>
    </section>
    <% } else { %>
    <section class="reading-context" aria-labelledby="decision-heading">
        <h2 id="decision-heading">처리 결과</h2>
        <dl class="profile-list">
            <div class="profile-row"><dt>처리 관리자</dt><dd><%= escapeRequestValue(detail.reviewer()) %></dd></div>
            <div class="profile-row"><dt>처리 일시</dt><dd><%= escapeRequestValue(detail.decidedAt()) %></dd></div>
        </dl>
        <div class="section-gap">
            <h3>처리 사유</h3>
            <p class="reading-body"><%= escapeRequestValue(detail.decisionReason()) %></p>
        </div>
        <% if (detail.bookId() != null) { %>
        <p class="section-gap"><a href="${pageContext.request.contextPath}/adminBookEdit.do?bookId=<%= detail.bookId() %>">연결된 공통 도서</a></p>
        <% } %>
    </section>
    <% } %>
</main>
</body>
</html>
