<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>로그인 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<header class="site-header">
    <div class="site-bar">
        <a class="brand" href="${pageContext.request.contextPath}/login.do">BOOKLOG</a>
        <nav class="site-nav" aria-label="주 메뉴">
            <a href="${pageContext.request.contextPath}/login.do">로그인</a>
            <a href="${pageContext.request.contextPath}/signup.do">회원가입</a>
        </nav>
    </div>
</header>
<main class="page page-narrow">
    <h1>${empty requestScope.loginError ? '로그인' : '로그인 실패'}</h1>
    <p class="intro">${empty requestScope.loginError ? '기록한 책과 생각을 다시 만나세요.' : '입력한 계정 정보를 확인해 주세요.'}</p>
    <p class="notice" role="status" ${requestScope.withdrawalCompleted ? '' : 'hidden'}>회원탈퇴가 완료되었습니다.</p>
    <form id="login-form" method="post" action="${pageContext.request.contextPath}/loginProcess.do">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        <h2>${empty requestScope.loginError ? '계정 입력' : '로그인 정보'}</h2>
        <div class="login-fields">
            <div class="field">
                <label for="id">아이디</label>
                <input class="control" id="id" name="id" type="text" autocomplete="username"
                       value="${requestScope.attemptedLoginId}" placeholder="입력해 주세요" required>
            </div>
            <div class="field">
                <label for="password">비밀번호</label>
                <input class="control" id="password" name="password" type="password"
                       autocomplete="current-password" placeholder="입력해 주세요" required>
            </div>
        </div>
        <label class="checkbox">
            <input name="rememberMe" type="checkbox" value="true" ${requestScope.rememberSelected ? 'checked' : ''}>
            로그인 상태 유지
        </label>
        <div class="notice" ${empty requestScope.loginError ? '' : 'hidden'}>
            <strong>로그인 상태 유지는 선택 사항이에요.</strong>
            기본은 브라우저 종료 시 로그아웃돼요. 선택하면 로그아웃 전까지 브라우저를 닫거나 다시 방문해도 로그인 상태가 유지돼요.
        </div>
        <div class="notice" role="alert" ${empty requestScope.loginError ? 'hidden' : ''}>
            <strong>${requestScope.loginError}</strong>
            입력한 정보를 확인한 뒤 다시 시도해 주세요.
        </div>
        <div class="actions">
            <a class="button button-secondary" href="${pageContext.request.contextPath}/signup.do" ${empty requestScope.loginError ? '' : 'hidden'}>회원가입</a>
            <button class="button" id="login-submit" type="submit" disabled>로그인</button>
        </div>
        <p class="aux-action"><a href="${pageContext.request.contextPath}/suspendedWithdrawal.do">정지 계정 탈퇴</a></p>
    </form>
</main>
<footer class="site-footer"><p>BOOKLOG · 책과 생각이 쌓이는 곳</p></footer>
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
