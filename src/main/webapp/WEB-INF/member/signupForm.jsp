<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>회원가입 | BOOKLOG</title>
    <style>
        main { max-width: 480px; margin: 64px auto; padding: 0 16px; }
        .field { display: grid; gap: 6px; margin-bottom: 16px; }
        .id-input { display: flex; align-items: stretch; gap: 8px; }
        .id-input input { min-width: 0; flex: 1; }
        input, button { box-sizing: border-box; padding: 10px; font: inherit; }
        button { cursor: pointer; }
        button:disabled { cursor: default; }
        .actions { display: grid; gap: 12px; margin-top: 24px; text-align: center; }
        #signup-error, #password-error { color: #9c2626; }
        #password-error { display: block; }
    </style>
</head>
<body>
<main>
    <h1>BOOKLOG 회원가입</h1>
    <form id="signup-form" method="post"
          action="${pageContext.request.contextPath}/signupProcess.do"
          data-check-url="${pageContext.request.contextPath}/signupCheckId.do">
        <div class="field">
            <label for="login-id">아이디</label>
            <div class="id-input">
                <input id="login-id" name="loginId" type="text" autocomplete="username"
                       pattern="[A-Za-z0-9_]{4,20}" maxlength="20" required
                       aria-describedby="id-hint id-status">
                <button id="check-id" type="button" disabled>중복 확인</button>
            </div>
            <small id="id-hint">영문, 숫자, 밑줄 4~20자</small>
            <output id="id-status" role="status"></output>
        </div>
        <div class="field">
            <label for="password">비밀번호</label>
            <input id="password" name="password" type="password" autocomplete="new-password"
                   required aria-describedby="password-hint password-error">
            <small id="password-hint">15~128자
                <output id="password-error" for="password" role="status"></output>
            </small>
        </div>
        <div class="field">
            <label for="password-confirm">비밀번호 확인</label>
            <input id="password-confirm" name="passwordConfirm" type="password"
                   autocomplete="new-password" required>
        </div>
        <div class="field">
            <label for="full-name">이름</label>
            <input id="full-name" name="fullName" type="text" autocomplete="name" required>
        </div>
        <div class="field">
            <label for="email">이메일</label>
            <input id="email" name="email" type="email" autocomplete="email"
                   maxlength="254" required>
        </div>
        <div class="field">
            <label for="nickname">닉네임</label>
            <input id="nickname" name="nickname" type="text" autocomplete="nickname"
                   required aria-describedby="nickname-hint">
            <small id="nickname-hint">2~20자</small>
        </div>
        <div class="field">
            <label for="phone">전화번호 (선택)</label>
            <input id="phone" name="phoneNo" type="tel" autocomplete="tel">
        </div>
        <p id="signup-error" role="alert"></p>
        <div class="actions">
            <button id="signup-submit" type="submit" disabled>가입하기</button>
            <a href="${pageContext.request.contextPath}/login.do">로그인으로 돌아가기</a>
        </div>
    </form>
</main>
<script>
    const form = document.querySelector("#signup-form");
    const loginId = form.elements.namedItem("loginId");
    const password = form.elements.namedItem("password");
    const confirmation = form.elements.namedItem("passwordConfirm");
    const fullName = form.elements.namedItem("fullName");
    const nickname = form.elements.namedItem("nickname");
    const phone = form.elements.namedItem("phoneNo");
    const idStatus = document.querySelector("#id-status");
    const error = document.querySelector("#signup-error");
    const passwordError = document.querySelector("#password-error");
    const checkButton = document.querySelector("#check-id");
    const submitButton = document.querySelector("#signup-submit");
    let checkedId = null;
    let checking = false;
    let submitting = false;

    function updateButtons() {
        const passwordLength = Array.from(password.value).length;
        const validPassword = passwordLength >= 15 && passwordLength <= 128;
        const showPasswordError = passwordLength > 0 && !validPassword;
        const passwordMessage = showPasswordError ? "비밀번호는 15~128자로 입력해 주세요." : "";
        if (passwordError.textContent !== passwordMessage) {
            passwordError.textContent = passwordMessage;
        }
        password.setAttribute("aria-invalid", String(showPasswordError));
        const nameLength = Array.from(fullName.value.trim()).length;
        const nicknameLength = Array.from(nickname.value.trim()).length;
        const phoneValue = phone.value.trim();
        const validPhone = !phoneValue || /^[0-9]{7,15}$/.test(phoneValue.replaceAll("-", ""));
        checkButton.disabled = checking || submitting || !loginId.validity.valid;
        submitButton.disabled = submitting || checkedId !== loginId.value
                || !form.matches(":valid") || !validPassword
                || confirmation.value !== password.value || nameLength < 1 || nameLength > 50
                || nicknameLength < 2 || nicknameLength > 20 || !validPhone;
    }

    form.addEventListener("input", function (event) {
        if (event.target === loginId) {
            checkedId = null;
            idStatus.textContent = "";
        }
        error.textContent = "";
        updateButtons();
    });

    checkButton.addEventListener("click", async function () {
        const candidate = loginId.value;
        const url = new URL(form.dataset.checkUrl, window.location.origin);
        url.searchParams.set("loginId", candidate);
        checkedId = null;
        checking = true;
        idStatus.textContent = "";
        updateButtons();

        try {
            const result = await fetch(url, { cache: "no-store" });
            if (!result.ok) {
                throw new Error("ID check failed");
            }
            const status = await result.json();
            if (loginId.value === candidate) {
                checkedId = status.available ? candidate : null;
                idStatus.textContent = status.available
                        ? "사용할 수 있는 아이디입니다." : "사용할 수 없는 아이디입니다.";
            }
        } catch {
            if (loginId.value === candidate) {
                idStatus.textContent = "아이디 확인을 완료하지 못했습니다.";
            }
        } finally {
            checking = false;
            updateButtons();
        }
    });

    form.addEventListener("submit", async function (event) {
        event.preventDefault();
        updateButtons();
        if (submitButton.disabled) {
            return;
        }

        submitting = true;
        error.textContent = "";
        updateButtons();

        try {
            const result = await fetch(form.action, {
                method: "POST",
                body: new URLSearchParams(new FormData(form))
            });
            if (result.redirected && result.ok) {
                window.location.assign(result.url);
            } else if (result.status === 400) {
                error.textContent = await result.text();
            } else {
                error.textContent = "회원가입을 완료하지 못했습니다.";
            }
        } catch {
            error.textContent = "서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.";
        } finally {
            submitting = false;
            updateButtons();
        }
    });

    updateButtons();
</script>
</body>
</html>
