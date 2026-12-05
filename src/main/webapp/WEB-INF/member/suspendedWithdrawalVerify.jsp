<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>이용 정지 계정 본인 확인 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<header class="site-header">
    <div class="site-bar">
        <a class="brand" href="${pageContext.request.contextPath}/login.do">BOOKLOG</a>
    </div>
</header>
<main class="page">
    <h1>이용 정지 계정 본인 확인</h1>
    <p class="intro">계정 이용이 정지되어 회원 기능을 이용할 수 없습니다.</p>
    <div class="notice">
        <strong>본인 탈퇴와 로그아웃은 이용할 수 있어요.</strong>
        본인 확인을 완료해도 서재·공개 글 등 일반 회원 기능은 열리지 않아요.
    </div>
    <form id="verify-form" method="post" action="${pageContext.request.contextPath}/suspendedWithdrawalVerify.do">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        <h2>탈퇴를 위한 본인 확인</h2>
        <p class="error" role="alert">${requestScope.verificationError}</p>
        <div class="field-grid">
            <div class="field">
                <label for="login-id">아이디 *</label>
                <input class="control" id="login-id" name="loginId" type="text" autocomplete="username"
                       pattern="[A-Za-z0-9_]{4,20}" maxlength="20" placeholder="입력해 주세요" required>
            </div>
            <div class="field">
                <label for="current-password">현재 비밀번호 *</label>
                <input class="control" id="current-password" name="currentPassword" type="password"
                       autocomplete="current-password" placeholder="입력해 주세요" required>
            </div>
        </div>
        <div class="actions actions-split">
            <button class="button" type="submit" disabled>본인 확인 후 탈퇴</button>
            <button class="button button-secondary" type="submit" form="verify-logout">로그아웃</button>
        </div>
    </form>
    <form id="verify-logout" method="post" action="${pageContext.request.contextPath}/logout.do">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
    </form>
</main>
<footer class="site-footer"><p>BOOKLOG · 책과 생각이 쌓이는 곳</p></footer>
<script>
    const form = document.querySelector("#verify-form");
    const submit = form.querySelector("button[type='submit']");
    function updateVerificationButton() {
        submit.disabled = !form.matches(":valid");
    }
    form.addEventListener("input", updateVerificationButton);
    form.addEventListener("change", updateVerificationButton);
    window.addEventListener("pageshow", updateVerificationButton);
    updateVerificationButton();
</script>
</body>
</html>
