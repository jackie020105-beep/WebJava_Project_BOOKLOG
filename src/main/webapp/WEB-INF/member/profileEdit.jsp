<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>회원정보 수정 | BOOKLOG</title>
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
    <h1>회원정보 수정</h1>
    <p class="intro">아이디를 제외한 내 정보를 변경할 수 있어요.</p>
    <form id="profile-edit" method="post" action="${pageContext.request.contextPath}/myProfileUpdate.do">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        <h2>수정 정보</h2>
        <p class="error" role="alert">${empty requestScope.profileErrorField ? requestScope.profileError : ''}</p>
        <div class="field-grid">
            <div class="field">
                <span class="field-label">아이디 (변경 불가)</span>
                <span class="control control-value">${requestScope.profileLoginId}</span>
            </div>
            <div class="field">
                <label for="current-password">현재 비밀번호 *</label>
                <input class="control" id="current-password" name="currentPassword" type="password" autocomplete="current-password"
                       placeholder="입력해 주세요" required aria-describedby="current-password-error"
                       aria-invalid="${requestScope.profileErrorField eq 'currentPassword'}">
                <p class="field-error" id="current-password-error" role="alert">${requestScope.profileErrorField eq 'currentPassword' ? requestScope.profileError : ''}</p>
            </div>
            <div class="field">
                <label for="nickname">닉네임 *</label>
                <input class="control" id="nickname" name="nickname" type="text" autocomplete="nickname"
                       value="${requestScope.profileNickname}" required aria-describedby="nickname-hint nickname-error nickname-format-error"
                       aria-invalid="${requestScope.profileErrorField eq 'nickname'}">
                <small class="hint" id="nickname-hint">2~20자 · 중복 불가</small>
                <p class="field-error" id="nickname-error" role="alert">${requestScope.profileErrorField eq 'nickname' ? requestScope.profileError : ''}</p>
                <output class="field-error" id="nickname-format-error" role="status"></output>
            </div>
            <div class="field">
                <label for="full-name">이름 *</label>
                <input class="control" id="full-name" name="fullName" type="text" autocomplete="name"
                       value="${requestScope.profileFullName}" required aria-describedby="name-hint full-name-format-error">
                <small class="hint" id="name-hint">최대 50자</small>
                <output class="field-error" id="full-name-format-error" role="status"></output>
            </div>
            <div class="field">
                <label for="email">이메일 *</label>
                <input class="control" id="email" name="email" type="email" autocomplete="email"
                       value="${requestScope.profileEmail}" required aria-describedby="email-format-error">
                <output class="field-error" id="email-format-error" role="status"></output>
            </div>
            <div class="field">
                <label for="phone">전화번호 (선택)</label>
                <input class="control" id="phone" name="phoneNo" type="tel" autocomplete="tel"
                       value="${requestScope.profilePhoneNo}" placeholder="입력해 주세요" aria-describedby="phone-hint phone-format-error">
                <small class="hint" id="phone-hint">비워서 저장하면 전화번호를 삭제해요.</small>
                <output class="field-error" id="phone-format-error" role="status"></output>
            </div>
            <div class="field">
                <label for="new-password">새 비밀번호 (선택)</label>
                <input class="control" id="new-password" name="newPassword" type="password" autocomplete="new-password"
                       placeholder="입력해 주세요" aria-describedby="password-rule new-password-error">
                <small class="hint" id="password-rule">15~128자. 비워두면 기존 비밀번호를 유지해요.</small>
                <output class="field-error" id="new-password-error" role="status"></output>
            </div>
            <div class="field">
                <label for="new-password-confirm">새 비밀번호 확인 (선택)</label>
                <input class="control" id="new-password-confirm" name="newPasswordConfirm" type="password"
                       placeholder="입력해 주세요" autocomplete="new-password" aria-describedby="new-password-confirm-error">
                <output class="field-error" id="new-password-confirm-error" role="status"></output>
            </div>
        </div>
        <div class="actions">
            <a class="button button-secondary" href="${pageContext.request.contextPath}/myProfile.do">취소</a>
            <button class="button" id="save-profile" type="submit" disabled>변경사항 저장</button>
        </div>
    </form>
</main>
<footer class="site-footer"><p>BOOKLOG · 책과 생각이 쌓이는 곳</p></footer>
<script src="${pageContext.request.contextPath}/assets/js/member-fields.js"></script>
<script>
        const profileForm = document.querySelector("#profile-edit");
        const saveButton = document.querySelector("#save-profile");
        const fields = profileForm.elements;
        const newPasswordField = fields.namedItem("newPassword");
        const confirmationField = fields.namedItem("newPasswordConfirm");
        const newPasswordError = document.querySelector("#new-password-error");
        const confirmationError = document.querySelector("#new-password-confirm-error");

        function lengthBetween(value, min, max) {
            const length = Array.from(value).length;
            return length >= min && length <= max;
        }

        function showPasswordError(field, output, message) {
            if (output.textContent !== message) {
                output.textContent = message;
            }
            field.setAttribute("aria-invalid", String(message !== ""));
        }

        function updateSaveButton() {
            const newPassword = newPasswordField.value;
            const confirmation = confirmationField.value;
            const validPasswordLength = newPassword === "" || lengthBetween(newPassword, 15, 128);
            const passwordsMatch = newPassword === confirmation;
            showPasswordError(newPasswordField, newPasswordError,
                    validPasswordLength ? "" : "새 비밀번호는 15~128자로 입력해 주세요.");
            showPasswordError(confirmationField, confirmationError,
                    confirmation !== "" && !passwordsMatch ? "비밀번호 확인이 일치하지 않습니다." : "");
            validateMemberFields(profileForm);
            saveButton.disabled = !profileForm.matches(":valid")
                    || profileForm.querySelector("[aria-invalid='true']") !== null
                    || !lengthBetween(fields.namedItem("currentPassword").value, 1, 128)
                    || !validPasswordLength || !passwordsMatch;
        }

        profileForm.addEventListener("input", function (event) {
            if ((event.target.id === "current-password" || event.target.id === "nickname")
                    && event.target.getAttribute("aria-invalid") === "true") {
                event.target.setAttribute("aria-invalid", "false");
                document.querySelector("#" + event.target.id + "-error").textContent = "";
            }
            updateSaveButton();
        });
        profileForm.addEventListener("change", updateSaveButton);
        window.addEventListener("pageshow", updateSaveButton);
        updateSaveButton();
    </script>
</body>
</html>
