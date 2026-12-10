<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="java.net.URLEncoder,java.nio.charset.StandardCharsets,booklog.admin.AdminBooksDAO.BookPage" %>
<%!
    private static String catalogText(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
%>
<%
    BookPage catalogPage = (BookPage) request.getAttribute("catalogPage");
    String catalogQuery = (String) request.getAttribute("catalogQuery");
    int catalogPageNumber = (Integer) request.getAttribute("catalogPageNumber");
    String catalogListUrl = request.getContextPath() + "/adminBooks.do?q="
            + URLEncoder.encode(catalogQuery, StandardCharsets.UTF_8) + "&amp;page=";
%>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>공통 도서 관리 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
    <style>
        .catalog-search { display: grid; grid-template-columns: minmax(0, 480px) auto; align-items: end; justify-content: start; gap: 12px; }
        .catalog-results { overflow-x: auto; margin-top: 24px; }
        .catalog-table { width: 100%; min-width: 720px; border-collapse: collapse; background: var(--surface); }
        .catalog-table th, .catalog-table td { padding: 12px 16px; border: 1px solid var(--border); text-align: left; overflow-wrap: anywhere; }
        .catalog-table th { background: var(--soft); }
        .catalog-pages { justify-content: center; }
    </style>
</head>
<body>
<%@ include file="header.jspf" %>
<main class="page">
    <h1>공통 도서 관리</h1>
    <% if (Boolean.TRUE.equals(request.getAttribute("adminBookSaved"))) { %>
        <p class="notice" role="status">공통 도서 정보를 저장했어요.</p>
    <% } %>
    <form class="catalog-search section-gap" action="${pageContext.request.contextPath}/adminBooks.do" method="get">
        <div class="field">
            <label for="catalog-search">도서 검색</label>
            <input class="control" id="catalog-search" name="q" type="search" maxlength="200"
                   placeholder="제목, 저자, 출판사, ISBN 또는 상품번호" value="<%= catalogText(catalogQuery) %>">
        </div>
        <button class="button" type="submit">검색</button>
    </form>
    <div class="catalog-results">
        <% if (catalogPage.books().isEmpty()) { %>
        <p class="notice"><%= catalogQuery.isEmpty() && catalogPageNumber == 1 ? "등록된 공통 도서가 없습니다." : "조건에 맞는 공통 도서가 없습니다." %></p>
        <% } else { %>
        <table class="catalog-table" aria-label="공통 도서 검색 결과">
            <thead>
                <tr><th scope="col">도서</th><th scope="col">저자</th><th scope="col">출판사</th>
                    <th scope="col">출처</th><th scope="col">ISBN</th><th scope="col">YES24 상품번호</th></tr>
            </thead>
            <tbody>
            <% for (var book : catalogPage.books()) { %>
                <tr>
                    <td><a href="${pageContext.request.contextPath}/adminBookEdit.do?bookId=<%= book.id() %>"><%= catalogText(book.title() == null ? "YES24 도서 #" + book.itemId() : book.title()) %></a></td>
                    <td><%= book.author() == null ? "—" : catalogText(book.author()) %></td>
                    <td><%= book.publisher() == null ? "—" : catalogText(book.publisher()) %></td>
                    <td><%= book.sourceLabel() %></td>
                    <td><%= book.isbn13() == null ? "—" : catalogText(book.isbn13()) %></td>
                    <td><%= book.itemId() == null ? "—" : catalogText(book.itemId()) %></td>
                </tr>
            <% } %>
            </tbody>
        </table>
        <% } %>
    </div>
    <% if (catalogPageNumber > 1 || catalogPage.hasNext()) { %>
    <nav class="actions catalog-pages" aria-label="공통 도서 페이지">
        <% if (catalogPageNumber > 1) { %>
        <a class="button button-secondary" href="<%= catalogListUrl + (catalogPageNumber - 1) %>">이전</a>
        <% } else { %>
        <button class="button button-secondary" type="button" disabled>이전</button>
        <% } %>
        <span aria-current="page"><%= catalogPageNumber %></span>
        <% if (catalogPage.hasNext()) { %>
        <a class="button button-secondary" href="<%= catalogListUrl + (catalogPageNumber + 1) %>">다음</a>
        <% } else { %>
        <button class="button button-secondary" type="button" disabled>다음</button>
        <% } %>
    </nav>
    <% } %>
</main>
</body>
</html>
