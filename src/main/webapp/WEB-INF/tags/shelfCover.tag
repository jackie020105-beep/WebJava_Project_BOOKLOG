<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ attribute name="book" required="true" type="booklog.book.vo.Book" %>
<%@ attribute name="contextPath" required="true" type="java.lang.String" %>
<%@ tag import="java.net.URI,booklog.book.vo.Book" %>
<%!
    private String externalCover(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        try {
            URI uri = URI.create(value);
            String scheme = uri.getScheme();
            return uri.getHost() != null && uri.getUserInfo() == null
                    && ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
                    ? uri.toASCIIString() : "";
        } catch (IllegalArgumentException error) {
            return "";
        }
    }
%>
<%
    Book coverBook = (Book) jspContext.getAttribute("book");
    String context = (String) jspContext.getAttribute("contextPath");
    String cover = coverBook.hasLocalCover()
            ? context + "/publicBookCover.do?bookId=" + coverBook.bookId()
            : externalCover(coverBook.coverUrl());
%>
<div class="shelf-cover">
    <% if (!cover.isEmpty()) { %>
    <img data-shelf-cover src="<%= cover.replace("&", "&amp;").replace("\"", "&quot;") %>"
         alt="" loading="lazy" referrerpolicy="no-referrer">
    <% } %>
    <span>표지 없음</span>
</div>
