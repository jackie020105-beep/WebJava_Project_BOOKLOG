<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="booklog.admin.AdminBooksDAO.BookRow,booklog.admin.AdminBooksDAO.Fields" %>
<%!
    private static String catalogText(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
%>
<%
    BookRow catalogBook = (BookRow) request.getAttribute("catalogBook");
    Fields catalogFields = (Fields) request.getAttribute("catalogFields");
    String catalogError = (String) request.getAttribute("catalogError");
    String externalCover = (String) request.getAttribute("catalogExternalCover");
    boolean localCover = catalogBook.coverId() != null;
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><%= catalogBook.yes24() ? "공통 도서 상세" : "공통 도서 정보 수정" %> | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <script defer src="${pageContext.request.contextPath}/assets/js/shelf-cover.js"></script>
    <style>
        .catalog-editor { max-width: 760px; }
        .catalog-editor textarea { min-height: 140px; resize: vertical; }
        .catalog-cover { width: fit-content; min-width: 108px; }
        .catalog-cover .shelf-cover { margin: 0; }
        .catalog-editor .checkbox { margin: 6px 0 0; }
    </style>
</head>
<body>
<%@ include file="header.jspf" %>
<main class="page">
    <p class="intro"><a href="${pageContext.request.contextPath}/adminBooks.do">공통 도서 목록으로 돌아가기</a></p>
    <h1><%= catalogBook.yes24() ? "공통 도서 상세" : "공통 도서 정보 수정" %></h1>
    <div class="catalog-editor">
        <dl class="profile-list section-gap">
            <div class="profile-row"><dt>도서 번호</dt><dd><%= catalogBook.id() %></dd></div>
            <div class="profile-row"><dt>정보 출처</dt><dd><%= catalogBook.sourceLabel() %></dd></div>
        </dl>
        <% if (catalogBook.yes24()) { %>
        <dl class="profile-list section-gap">
            <div class="profile-row"><dt>YES24 상품번호</dt><dd><%= catalogText(catalogBook.itemId()) %></dd></div>
            <% if (catalogBook.title() != null) { %>
            <div class="profile-row"><dt>제목</dt><dd><%= catalogText(catalogBook.title()) %></dd></div>
            <% } %>
        </dl>
        <p class="notice section-gap">YES24 제공 정보는 직접 수정할 수 없습니다.</p>
        <% } else { %>
        <form class="field-grid section-gap" method="post" enctype="multipart/form-data"
              action="${pageContext.request.contextPath}/adminBookSave.do">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <input type="hidden" name="bookId" value="<%= catalogBook.id() %>">
            <% if (catalogError != null) { %>
            <p class="error field-wide" role="alert"><%= catalogText(catalogError) %></p>
            <% } %>
            <div class="field field-wide">
                <label for="catalog-title">제목 (필수)</label>
                <input class="control" id="catalog-title" name="title" maxlength="200" required value="<%= catalogText(catalogFields.title()) %>">
            </div>
            <div class="field">
                <label for="catalog-author">저자 (필수)</label>
                <input class="control" id="catalog-author" name="author" maxlength="100" required value="<%= catalogText(catalogFields.author()) %>">
            </div>
            <div class="field">
                <label for="catalog-publisher">출판사</label>
                <input class="control" id="catalog-publisher" name="publisher" maxlength="100" value="<%= catalogText(catalogFields.publisher()) %>">
            </div>
            <div class="field">
                <label for="catalog-isbn">ISBN</label>
                <input class="control" id="catalog-isbn" name="isbn13" maxlength="13" inputmode="numeric" pattern="[0-9]{13}" value="<%= catalogText(catalogFields.isbn13()) %>">
                <span class="hint">숫자 13자리</span>
            </div>
            <div class="field field-wide">
                <label for="catalog-summary">책 소개</label>
                <textarea class="control" id="catalog-summary" name="summary" maxlength="5000" rows="5"><%= catalogText(catalogFields.summary()) %></textarea>
            </div>
            <div class="field field-wide">
                <label for="catalog-cover">표지 이미지</label>
                <div class="catalog-cover">
                    <div class="shelf-cover">
                        <% if (localCover) { %>
                        <img data-shelf-cover src="${pageContext.request.contextPath}/adminBookCover.do?bookId=<%= catalogBook.id() %>" alt="현재 표지">
                        <% } else if (!externalCover.isEmpty()) { %>
                        <img data-shelf-cover src="<%= catalogText(externalCover) %>" alt="현재 표지" referrerpolicy="no-referrer">
                        <% } %>
                        <span>표지 없음</span>
                    </div>
                    <% if (localCover || !externalCover.isEmpty()) { %>
                    <p class="hint"><%= localCover ? "로컬 파일" : "외부 주소" %></p>
                    <% } %>
                </div>
                <input class="control" id="catalog-cover" name="cover" type="file" accept=".jpg,.jpeg,.png" aria-describedby="catalog-cover-hint">
                <span class="hint" id="catalog-cover-hint">JPG 또는 PNG 한 장, 최대 5MB</span>
                <% if (localCover || !externalCover.isEmpty()) { %>
                <label class="checkbox"><input type="checkbox" name="removeCover" value="true"> 현재 표지 삭제</label>
                <% } %>
            </div>
            <div class="actions field-wide">
                <a class="button button-secondary" href="${pageContext.request.contextPath}/adminBooks.do">취소</a>
                <button class="button" type="submit">저장</button>
            </div>
        </form>
        <% } %>
    </div>
</main>
</body>
</html>
