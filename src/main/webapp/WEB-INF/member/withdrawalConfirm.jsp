<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>회원탈퇴 | BOOKLOG</title>
    <style>
        main { max-width: 480px; margin: 64px auto; padding: 0 16px; }
        .field { display: grid; gap: 6px; margin: 24px 0; }
        .field input, button { box-sizing: border-box; padding: 10px; font: inherit; }
        .actions { display: flex; align-items: center; gap: 16px; }
        .error { color: #9c2626; }
        .error:empty { display: none; }
        fieldset { border: 0; margin: 0; padding: 0; }
    </style>
</head>
<body>
    <main>
        <form method="post" action="${pageContext.request.contextPath}/logout.do"
              ${requestScope.suspendedWithdrawal ? "" : "hidden"}>
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <button type="submit">로그아웃</button>
        </form>
        <h1>회원탈퇴</h1>
        <p>탈퇴하면 계정과 로그인 유지 정보가 삭제되며 계정을 복구할 수 없어요.</p>
        <p class="error" role="alert">${requestScope.withdrawalError}</p>

        <p role="status" ${requestScope.suspendedWithdrawal ? "" : "hidden"}>
            본인 확인이 완료되었습니다.
        </p>
        <form method="post"
              action="${pageContext.request.contextPath}${requestScope.suspendedWithdrawal ? '/suspendedWithdrawalProcess.do' : '/withdrawalProcess.do'}">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <fieldset ${requestScope.suspendedWithdrawal ? "hidden disabled" : ""}>
                <div class="field">
                    <label for="current-password">현재 비밀번호</label>
                    <input id="current-password" name="currentPassword" type="password"
                           autocomplete="current-password" required>
                </div>
            </fieldset>
            <div class="actions">
                <button type="submit">탈퇴하기</button>
                <a href="${pageContext.request.contextPath}/myProfile.do"
                   ${requestScope.suspendedWithdrawal ? "hidden" : ""}>취소</a>
                <button type="submit" formaction="${pageContext.request.contextPath}/suspendedWithdrawalCancel.do"
                        formnovalidate ${requestScope.suspendedWithdrawal ? "" : "hidden"}>취소</button>
            </div>
        </form>
    </main>
</body>
</html>
