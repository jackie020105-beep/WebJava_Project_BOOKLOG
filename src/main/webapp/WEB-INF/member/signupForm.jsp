<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>회원가입 | BOOKLOG</title>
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
<main class="page">
    <h1>회원가입</h1>
    <p class="intro">나만의 서재와 독서 기록을 시작하세요.</p>
    <form id="signup-form" method="post" action="${pageContext.request.contextPath}/signupProcess.do" data-check-url="${pageContext.request.contextPath}/signupCheckId.do">
        <h2>가입 정보</h2>
        <div class="field-grid">
            <div class="field">
                <label for="login-id">아이디 *</label>
                <div class="id-input">
                    <input class="control" id="login-id" name="loginId" type="text" autocomplete="username"
                           pattern="[A-Za-z0-9_]{4,20}" maxlength="20" required placeholder="입력해 주세요"
                           aria-describedby="id-hint id-status">
                    <button class="button" id="check-id" type="button" disabled>중복 확인</button>
                </div>
                <small class="hint" id="id-hint">영문 · 숫자 · 밑줄 4~20자</small>
                <output class="field-status" id="id-status" role="status"></output>
            </div>
            <div class="field">
                <label for="nickname">공개용 닉네임 *</label>
                <input class="control" id="nickname" name="nickname" type="text" autocomplete="nickname"
                       required placeholder="입력해 주세요" aria-describedby="nickname-hint nickname-error nickname-format-error">
                <small class="hint" id="nickname-hint">2~20자 · 중복 불가</small>
                <output class="field-error" id="nickname-error" role="status"></output>
                <output class="field-error" id="nickname-format-error" role="status"></output>
            </div>
            <div class="field">
                <label for="password">비밀번호 *</label>
                <input class="control" id="password" name="password" type="password" autocomplete="new-password"
                       required placeholder="입력해 주세요" aria-describedby="password-hint password-error">
                <small class="hint" id="password-hint">15~128자</small>
                <output class="field-error" id="password-error" for="password" role="status"></output>
            </div>
            <div class="field">
                <label for="password-confirm">비밀번호 확인 *</label>
                <input class="control" id="password-confirm" name="passwordConfirm" type="password"
                       autocomplete="new-password" required placeholder="입력해 주세요"
                       aria-describedby="confirmation-hint confirmation-error">
                <small class="hint" id="confirmation-hint">비밀번호를 다시 입력해 주세요.</small>
                <output class="field-error" id="confirmation-error" role="status"></output>
            </div>
            <div class="field">
                <label for="full-name">이름 *</label>
                <input class="control" id="full-name" name="fullName" type="text" autocomplete="name" required
                       placeholder="입력해 주세요" aria-describedby="name-hint full-name-format-error">
                <small class="hint" id="name-hint">최대 50자</small>
                <output class="field-error" id="full-name-format-error" role="status"></output>
            </div>
            <div class="field">
                <label for="email">이메일 *</label>
                <input class="control" id="email" name="email" type="email" autocomplete="email"
                       maxlength="254" required placeholder="입력해 주세요" aria-describedby="email-hint email-format-error">
                <small class="hint" id="email-hint">예: book@example.com</small>
                <output class="field-error" id="email-format-error" role="status"></output>
            </div>
            <div class="field field-wide">
                <label for="phone">전화번호 (선택)</label>
                <input class="control" id="phone" name="phoneNo" type="tel" autocomplete="tel"
                       placeholder="입력해 주세요" aria-describedby="phone-hint phone-error phone-format-error">
                <small class="hint" id="phone-hint">숫자 7~15자리 · 하이픈 입력 가능</small>
                <output class="field-error" id="phone-error" role="status"></output>
                <output class="field-error" id="phone-format-error" role="status"></output>
            </div>
        </div>
        <p class="error section-gap" id="signup-error" role="alert"></p>
        <div class="actions">
            <a class="button button-secondary" href="${pageContext.request.contextPath}/login.do">로그인으로 돌아가기</a>
            <button class="button" id="signup-submit" type="submit" disabled>가입하기</button>
        </div>
    </form>
</main>
<footer class="site-footer"><p>BOOKLOG · 책과 생각이 쌓이는 곳</p></footer>
<script src="${pageContext.request.contextPath}/assets/js/member-fields.js"></script>
<script>
    const form = document.querySelector("#signup-form");
    const loginId = form.elements.namedItem("loginId");
    const password = form.elements.namedItem("password");
    const confirmation = form.elements.namedItem("passwordConfirm");
    const nickname = form.elements.namedItem("nickname");
    const phone = form.elements.namedItem("phoneNo");
    const idStatus = document.querySelector("#id-status");
    const error = document.querySelector("#signup-error");
    const passwordError = document.querySelector("#password-error");
    const confirmationError = document.querySelector("#confirmation-error");
    const fieldErrors = new Map([
        ["사용할 수 없는 아이디입니다.", [loginId, idStatus]],
        ["사용할 수 없는 닉네임입니다.", [nickname, document.querySelector("#nickname-error")]],
        ["이미 사용 중인 닉네임입니다.", [nickname, document.querySelector("#nickname-error")]],
        ["이미 사용 중인 전화번호입니다.", [phone, document.querySelector("#phone-error")]]
    ]);
    let serverField = null;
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
        const mismatch = confirmation.value !== "" && confirmation.value !== password.value;
        const confirmationMessage = mismatch ? "비밀번호 확인이 일치하지 않습니다." : "";
        if (confirmationError.textContent !== confirmationMessage) {
            confirmationError.textContent = confirmationMessage;
        }
        confirmation.setAttribute("aria-invalid", String(mismatch));
        validateMemberFields(form);
        checkButton.disabled = checking || submitting || !loginId.validity.valid;
        submitButton.disabled = submitting || serverField !== null || checkedId !== loginId.value
                || !form.matches(":valid") || !validPassword
                || confirmation.value !== password.value;
    }

    form.addEventListener("input", function (event) {
        if (serverField && serverField[0] === event.target) {
            serverField[0].removeAttribute("aria-invalid");
            serverField[1].textContent = "";
            serverField = null;
        }
        if (event.target === loginId) {
            checkedId = null;
            const invalid = loginId.value !== "" && !loginId.validity.valid;
            idStatus.textContent = invalid ? "사용할 수 없는 아이디입니다." : "";
            loginId.setAttribute("aria-invalid", String(invalid));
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
                loginId.setAttribute("aria-invalid", String(!status.available));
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
                const message = await result.text();
                serverField = fieldErrors.get(message) ?? null;
                if (serverField) {
                    serverField[0].setAttribute("aria-invalid", "true");
                    serverField[1].textContent = serverField[0] === nickname
                            ? "사용할 수 없는 닉네임입니다." : message;
                    if (serverField[0] === loginId) {
                        checkedId = null;
                    }
                    serverField[0].focus();
                } else {
                    error.textContent = message;
                }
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
