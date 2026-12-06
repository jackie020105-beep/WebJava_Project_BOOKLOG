<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.book.vo.BookRequestInput" %>
<%!
    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
%>
<%
    BookRequestInput input = (BookRequestInput) request.getAttribute("bookRequestInput");
    Long priorId = (Long) request.getAttribute("bookPriorRequestId");
    String error = (String) request.getAttribute("bookRequestError");
    String coverError = (String) request.getAttribute("bookRequestCoverError");
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>없는 책 등록 요청 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <script defer src="${pageContext.request.contextPath}/assets/js/book-request.js"></script>
    <style>
        .request-form { max-width: 650px; margin-top: 24px; }
        .request-form textarea { min-height: 140px; resize: vertical; }
    </style>
</head>
<body>
<%@ include file="bookRequestHeader.jspf" %>
<main class="page">
    <p class="intro"><a href="${pageContext.request.contextPath}/bookSearch.do">도서 찾기로 돌아가기</a></p>
    <h1><%= priorId == null ? "없는 책 등록 요청" : "반려 요청 보완" %></h1>
    <form class="request-form" data-book-request-form method="post" enctype="multipart/form-data" action="${pageContext.request.contextPath}/bookRequestCreate.do">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        <% if (priorId != null) { %>
        <input type="hidden" name="priorRequestId" value="<%= priorId %>">
        <% } %>
        <% if (error != null) { %>
        <p class="error" role="alert"><%= escapeHtml(error) %></p>
        <% } %>
        <div class="field">
            <label for="request-title">제목 (필수)</label>
            <input class="control" id="request-title" name="title" maxlength="200" required value="<%= escapeHtml(input.title()) %>">
        </div>
        <div class="field">
            <label for="request-author">저자 (필수)</label>
            <input class="control" id="request-author" name="author" maxlength="100" required value="<%= escapeHtml(input.author()) %>">
        </div>
        <div class="field">
            <label for="request-publisher">출판사 (선택)</label>
            <input class="control" id="request-publisher" name="publisher" maxlength="100" value="<%= escapeHtml(input.publisher()) %>">
        </div>
        <div class="field">
            <label for="request-isbn">ISBN (선택)</label>
            <input class="control" id="request-isbn" name="isbn13" inputmode="numeric" pattern="[0-9]{13}"
                   maxlength="13" aria-describedby="request-isbn-help" value="<%= escapeHtml(input.isbn13()) %>">
            <span class="hint" id="request-isbn-help">숫자 13자리</span>
        </div>
        <div class="field">
            <label for="request-reason">등록 요청 사유 (필수)</label>
            <textarea class="control" id="request-reason" name="reason" rows="5" required><%= escapeHtml(input.reason()) %></textarea>
        </div>
        <div class="field">
            <label for="request-cover">표지 첨부 (선택)</label>
            <input class="control" id="request-cover" name="cover" type="file"
                   accept=".jpg,.jpeg,.png" aria-describedby="request-cover-help request-cover-error"
                   <%= coverError == null ? "" : "aria-invalid=\"true\"" %>>
            <span class="hint" id="request-cover-help">JPG·PNG 한 장, 최대 5MB</span>
            <p class="error" id="request-cover-error" role="alert"<%= coverError == null ? " hidden" : "" %>><%= escapeHtml(coverError) %></p>
        </div>
        <div class="actions">
            <button class="button" type="submit"><%= priorId == null ? "등록 요청하기" : "보완해서 다시 요청하기" %></button>
            <a class="button button-secondary" href="${pageContext.request.contextPath}/myBookRequests.do">내 도서 등록 요청</a>
        </div>
    </form>
</main>
</body>
</html>
