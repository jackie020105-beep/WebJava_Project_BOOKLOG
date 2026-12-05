<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>로그인 | BOOKLOG</title>
    <style>
        main { max-width: 480px; margin: 64px auto; padding: 0 16px; }
        .field { display: grid; gap: 6px; margin-bottom: 16px; }
        .field input, button { box-sizing: border-box; width: 100%; padding: 10px; font: inherit; }
        .actions { display: grid; gap: 12px; margin-top: 24px; }
        .actions a { padding: 10px; border: 1px solid currentColor; border-radius: 3px; text-align: center; }
        .notice { padding: 12px; background: #eef8f1; color: #245737; }
        .error { color: #9c2626; }
        .error:empty { display: none; }
    </style>
</head>
<body>
    <main>
        <h1>BOOKLOG 로그인</h1>
        <p class="notice" role="status" ${requestScope.withdrawalCompleted ? "" : "hidden"}>
            회원탈퇴가 완료되었습니다.
        </p>
        <p class="error" role="alert">${requestScope.loginError}</p>

        <form id="login-form" method="post" action="${pageContext.request.contextPath}/loginProcess.do">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <div class="field">
                <label for="id">아이디</label>
                <input id="id" name="id" type="text" autocomplete="username" required>
            </div>

            <div class="field">
                <label for="password">비밀번호</label>
                <input id="password" name="password" type="password"
                       autocomplete="current-password" required>
            </div>

            <label>
                <input name="rememberMe" type="checkbox" value="true" ${requestScope.rememberSelected ? "checked" : ""}>
                로그인 상태 유지
            </label>

            <div class="actions">
                <button id="login-submit" type="submit" disabled>로그인</button>
                <a href="${pageContext.request.contextPath}/signup.do">회원가입</a>
                <a href="${pageContext.request.contextPath}/suspendedWithdrawal.do">정지 계정 탈퇴</a>
            </div>
        </form>
    </main>
    <script>
        const loginForm = document.querySelector("#login-form");
        const loginButton = document.querySelector("#login-submit");

        function updateLoginButton() {
            loginButton.disabled = !loginForm.matches(":valid");
        }

        loginForm.addEventListener("input", updateLoginButton);
        loginForm.addEventListener("change", updateLoginButton);
        window.addEventListener("pageshow", updateLoginButton);
        updateLoginButton();
    </script>
</body>
</html>
