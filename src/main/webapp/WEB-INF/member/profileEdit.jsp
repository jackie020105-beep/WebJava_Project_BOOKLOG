<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>회원정보 수정 | BOOKLOG</title>
    <style>
        main { max-width: 480px; margin: 64px auto; padding: 0 16px; }
        .field { display: grid; gap: 6px; margin-bottom: 16px; }
        .field input, button { box-sizing: border-box; width: 100%; padding: 10px; font: inherit; }
        .actions { display: grid; gap: 12px; margin-top: 24px; text-align: center; }
        .error { color: #9c2626; }
        .error:empty { display: none; }
    </style>
</head>
<body>
    <main>
        <h1>회원정보 수정</h1>
        <p class="error" role="alert">${requestScope.profileError}</p>
        <form id="profile-edit" method="post"
              action="${pageContext.request.contextPath}/myProfileUpdate.do">
            <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
            <div class="field">
                <span>아이디</span>
                <strong>${requestScope.profileLoginId}</strong>
            </div>
            <div class="field">
                <label for="current-password">현재 비밀번호</label>
                <input id="current-password" name="currentPassword" type="password"
                       autocomplete="current-password" required>
            </div>
            <div class="field">
                <label for="new-password">새 비밀번호 (선택)</label>
                <input id="new-password" name="newPassword" type="password"
                       autocomplete="new-password" aria-describedby="password-rule">
                <small id="password-rule">15~128자. 비워두면 기존 비밀번호를 유지해요.</small>
            </div>
            <div class="field">
                <label for="new-password-confirm">새 비밀번호 확인</label>
                <input id="new-password-confirm" name="newPasswordConfirm" type="password"
                       autocomplete="new-password">
            </div>
            <div class="field">
                <label for="full-name">이름</label>
                <input id="full-name" name="fullName" type="text" autocomplete="name"
                       value="${requestScope.profileFullName}" required>
            </div>
            <div class="field">
                <label for="email">이메일</label>
                <input id="email" name="email" type="email" autocomplete="email"
                       value="${requestScope.profileEmail}" required>
            </div>
            <div class="field">
                <label for="nickname">닉네임</label>
                <input id="nickname" name="nickname" type="text" autocomplete="nickname"
                       value="${requestScope.profileNickname}" required>
            </div>
            <div class="field">
                <label for="phone">전화번호 (선택)</label>
                <input id="phone" name="phoneNo" type="tel" autocomplete="tel"
                       value="${requestScope.profilePhoneNo}">
            </div>
            <div class="actions">
                <button id="save-profile" type="submit" disabled>저장</button>
                <a href="${pageContext.request.contextPath}/myProfile.do">취소</a>
            </div>
        </form>
    </main>
    <script>
        const profileForm = document.querySelector("#profile-edit");
        const saveButton = document.querySelector("#save-profile");
        const fields = profileForm.elements;

        function lengthBetween(value, min, max) {
            const length = Array.from(value).length;
            return length >= min && length <= max;
        }

        function updateSaveButton() {
            const newPassword = fields.namedItem("newPassword").value;
            const confirmation = fields.namedItem("newPasswordConfirm").value;
            const phone = fields.namedItem("phoneNo").value.trim();
            const email = fields.namedItem("email").value.trim();
            const passwordValid = newPassword === "" ||
                    (lengthBetween(newPassword, 15, 128) && newPassword === confirmation);
            const emailValid = lengthBetween(email, 1, 254)
                    && /^[^\s@]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+$/u.test(email);
            saveButton.disabled = !profileForm.matches(":valid")
                    || !lengthBetween(fields.namedItem("currentPassword").value, 1, 128)
                    || !passwordValid || !emailValid
                    || !lengthBetween(fields.namedItem("fullName").value.trim(), 1, 50)
                    || !lengthBetween(fields.namedItem("nickname").value.trim(), 2, 20)
                    || (phone !== "" && !/^[0-9]{7,15}$/.test(phone.replaceAll("-", "")));
        }

        profileForm.addEventListener("input", updateSaveButton);
        profileForm.addEventListener("change", updateSaveButton);
        window.addEventListener("pageshow", updateSaveButton);
        updateSaveButton();
    </script>
</body>
</html>
