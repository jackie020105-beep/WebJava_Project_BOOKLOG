<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>본인 회원탈퇴 확인 | BOOKLOG</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/member.css">
</head>
<body>
<header class="site-header">
    <div class="site-bar">
        <span class="brand" ${requestScope.suspendedWithdrawal ? '' : 'hidden'}>BOOKLOG</span>
        <a class="brand" href="${pageContext.request.contextPath}/myLibrary.do" ${requestScope.suspendedWithdrawal ? 'hidden' : ''}>BOOKLOG</a>
        <nav class="site-nav" aria-label="주 메뉴">
            <a href="${pageContext.request.contextPath}/myLibrary.do" ${requestScope.suspendedWithdrawal ? 'hidden' : ''}>내 서재</a>
            <% if (!Boolean.TRUE.equals(request.getAttribute("suspendedWithdrawal"))) { %>
            <a href="${pageContext.request.contextPath}/bookSearch.do">도서 찾기</a>
            <a href="${pageContext.request.contextPath}/publicReadingNotes.do">공개 독후감</a>
            <a href="${pageContext.request.contextPath}/quotes.do">글귀</a>
            <a href="${pageContext.request.contextPath}/savedQuotes.do">저장한 글귀</a>
            <% } %>
            <a href="${pageContext.request.contextPath}/myProfile.do" ${requestScope.suspendedWithdrawal ? 'hidden' : ''}>내 정보</a>
            <form method="post" action="${pageContext.request.contextPath}/logout.do">
                <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
                <button class="nav-button" type="submit">로그아웃</button>
            </form>
        </nav>
    </div>
</header>
<main class="confirmation-page">
    <article class="confirmation-panel" aria-labelledby="withdrawal-title">
        <h1 id="withdrawal-title">본인 회원탈퇴 확인</h1>
        <div class="notice">
            <strong>계정 개인정보와 인증 정보가 삭제되며 복구할 수 없어요.</strong>
            <p>삭제·보존 정책상 서재·본인 글·반응·등록 요청 자료는 삭제 대상이에요. 공통 도서·사용 중인 공통 표지·다른 회원 자료는 유지돼요. 신고·제재 최소 이력은 탈퇴일로부터 89일이 되면 자동 정리돼요.</p>
        </div>
        <form id="withdrawal-form" method="post"
              action="${pageContext.request.contextPath}${requestScope.suspendedWithdrawal ? '/suspendedWithdrawalProcess.do' : '/withdrawalProcess.do'}">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <h2>본인 확인</h2>
            <p class="error" role="alert">${requestScope.withdrawalError}</p>
            <div class="notice" role="status" ${requestScope.suspendedWithdrawal ? '' : 'hidden'}>본인 확인을 완료했어요.</div>
            <fieldset ${requestScope.suspendedWithdrawal ? 'hidden disabled' : ''}>
                <div class="field">
                    <label for="current-password">현재 비밀번호 *</label>
                    <input class="control" id="current-password" name="currentPassword" type="password"
                           autocomplete="current-password" placeholder="입력해 주세요" required>
                </div>
            </fieldset>
            <h2 class="section-gap">최종 확인</h2>
            <div class="actions">
                <a class="button button-secondary" href="${pageContext.request.contextPath}/myProfile.do"
                   ${requestScope.suspendedWithdrawal ? 'hidden' : ''}>취소</a>
                <button class="button button-secondary" type="submit" form="suspended-withdrawal-cancel"
                        ${requestScope.suspendedWithdrawal ? '' : 'hidden'}>취소</button>
                <button class="button button-danger" id="withdrawal-submit" type="submit"
                        ${requestScope.suspendedWithdrawal ? '' : 'disabled'}>탈퇴</button>
            </div>
        </form>
        <form id="suspended-withdrawal-cancel" method="post" action="${pageContext.request.contextPath}/suspendedWithdrawalCancel.do">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        </form>
    </article>
</main>
<footer class="site-footer"><p>BOOKLOG · 책과 생각이 쌓이는 곳</p></footer>
<script>
    const form = document.querySelector("#withdrawal-form");
    const withdrawButton = document.querySelector("#withdrawal-submit");
    const currentPassword = document.querySelector("#current-password");
    currentPassword.addEventListener("keydown", function (event) {
        if (event.key === "Enter") {
            event.preventDefault();
            if (!withdrawButton.disabled) {
                withdrawButton.focus();
            }
        }
    });

    function updateWithdrawalButton() {
        withdrawButton.disabled = !form.matches(":valid");
    }
    form.addEventListener("input", updateWithdrawalButton);
    form.addEventListener("change", updateWithdrawalButton);
    window.addEventListener("pageshow", updateWithdrawalButton);
    updateWithdrawalButton();
</script>
</body>
</html>
