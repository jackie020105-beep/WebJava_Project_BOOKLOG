<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>내 정보 | BOOKLOG</title>
    <style>
        main { max-width: 480px; margin: 64px auto; padding: 0 16px; }
        dl { margin: 24px 0; }
        .field { display: grid; grid-template-columns: 96px minmax(0, 1fr); gap: 16px;
                 padding: 12px 0; border-bottom: 1px solid #dedede; }
        dt { font-weight: bold; }
        dd { margin: 0; overflow-wrap: anywhere; }
        button { padding: 10px 16px; font: inherit; cursor: pointer; }
    </style>
</head>
<body>
    <main>
        <h1>내 정보</h1>
        <dl>
            <div class="field"><dt>아이디</dt><dd>${requestScope.profileLoginId}</dd></div>
            <div class="field"><dt>이름</dt><dd>${requestScope.profileFullName}</dd></div>
            <div class="field"><dt>이메일</dt><dd>${requestScope.profileEmail}</dd></div>
            <div class="field"><dt>닉네임</dt><dd>${requestScope.profileNickname}</dd></div>
            <div class="field"><dt>전화번호</dt><dd>${requestScope.profilePhoneNo}</dd></div>
        </dl>
        <p><a href="${pageContext.request.contextPath}/myProfileEdit.do">수정</a></p>
        <p><a href="${pageContext.request.contextPath}/withdrawal.do">회원탈퇴</a></p>
        <form method="post" action="${pageContext.request.contextPath}/logout.do">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <button type="submit">로그아웃</button>
        </form>
    </main>
</body>
</html>
