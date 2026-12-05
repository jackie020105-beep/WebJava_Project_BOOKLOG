<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>${requestScope.homeTitle} | BOOKLOG</title>
    <style>
        main { max-width: 480px; margin: 64px auto; padding: 0 16px; }
        .error { color: #9c2626; }
        .error:empty { display: none; }
    </style>
</head>
<body>
    <main>
        <h1>${requestScope.homeTitle}</h1>
        <p><strong>${requestScope.loginId}</strong> 계정으로 로그인했어요.</p>
        <p ${requestScope.canViewProfile ? "" : "hidden"}>
            <a href="${pageContext.request.contextPath}/myProfile.do">내 정보</a>
        </p>
        <p class="error" role="alert">${requestScope.logoutError}</p>
        <form method="post" action="${pageContext.request.contextPath}/logout.do">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <button type="submit">로그아웃</button>
        </form>
    </main>
</body>
</html>
