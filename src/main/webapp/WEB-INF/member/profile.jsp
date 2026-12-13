<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>내 정보 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<header class="site-header">
    <div class="site-bar">
        <a class="brand" href="${pageContext.request.contextPath}/myLibrary.do">BOOKLOG</a>
        <nav class="site-nav" aria-label="주 메뉴">
            <a href="${pageContext.request.contextPath}/myLibrary.do">내 서재</a>
            <a href="${pageContext.request.contextPath}/bookSearch.do">도서 찾기</a>
            <a href="${pageContext.request.contextPath}/publicReadingNotes.do">공개 독후감</a>
            <a href="${pageContext.request.contextPath}/quotes.do">글귀</a>
            <a href="${pageContext.request.contextPath}/savedQuotes.do">저장한 글귀</a>
            <a href="${pageContext.request.contextPath}/myProfile.do">내 정보</a>
            <form method="post" action="${pageContext.request.contextPath}/logout.do">
                <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                <button class="nav-button" type="submit">로그아웃</button>
            </form>
        </nav>
    </div>
</header>
<main class="page">
    <h1>내 정보</h1>
    <p class="intro">내 계정 정보와 공개용 닉네임을 확인하세요.</p>
    <h2>회원 정보</h2>
    <dl class="profile-list">
        <div class="profile-row"><dt>아이디</dt><dd>${requestScope.profileLoginId}</dd></div>
        <div class="profile-row"><dt>닉네임</dt><dd>${requestScope.profileNickname}</dd></div>
        <div class="profile-row"><dt>이름</dt><dd>${requestScope.profileFullName}</dd></div>
        <div class="profile-row"><dt>이메일</dt><dd>${requestScope.profileEmail}</dd></div>
        <div class="profile-row"><dt>전화번호</dt><dd>${requestScope.profilePhoneNo}</dd></div>
    </dl>
    <div class="actions">
        <a class="button" href="${pageContext.request.contextPath}/myProfileEdit.do">회원정보 수정</a>
        <a class="button button-danger" href="${pageContext.request.contextPath}/withdrawal.do">회원탈퇴</a>
    </div>
</main>
<footer class="site-footer"><p>BOOKLOG · 책과 생각이 쌓이는 곳</p></footer>

</body>
</html>
