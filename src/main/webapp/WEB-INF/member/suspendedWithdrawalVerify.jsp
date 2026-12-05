<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>정지 계정 본인 확인 | BOOKLOG</title>
    <style>
        main { max-width: 480px; margin: 64px auto; padding: 0 16px; }
        .field { display: grid; gap: 6px; margin: 16px 0; }
        input, button { box-sizing: border-box; padding: 10px; font: inherit; }
        .actions { display: flex; align-items: center; gap: 16px; margin-top: 24px; }
        .error { color: #9c2626; }
        .error:empty { display: none; }
    </style>
</head>
<body>
    <main>
        <h1>정지 계정 본인 확인</h1>
        <p>이용 정지 중에는 회원탈퇴를 위한 본인 확인만 할 수 있어요.</p>
        <p class="error" role="alert">${requestScope.verificationError}</p>
        <form method="post" action="${pageContext.request.contextPath}/suspendedWithdrawalVerify.do">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <div class="field">
                <label for="login-id">아이디</label>
                <input id="login-id" name="loginId" type="text" autocomplete="username"
                       pattern="[A-Za-z0-9_]{4,20}" maxlength="20" required>
            </div>
            <div class="field">
                <label for="current-password">현재 비밀번호</label>
                <input id="current-password" name="currentPassword" type="password"
                       autocomplete="current-password" required>
            </div>
            <div class="actions">
                <button type="submit">본인 확인</button>
                <a href="${pageContext.request.contextPath}/login.do">로그인으로 돌아가기</a>
            </div>
        </form>
    </main>
</body>
</html>
