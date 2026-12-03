<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <title>로그인 | BOOKLOG</title>
    <style>
        main {
            max-width: 480px;
            margin: 64px auto;
            padding: 0 16px;
        }

        .field {
            display: grid;
            gap: 6px;
            margin-bottom: 16px;
        }

        .field input,
        button {
            box-sizing: border-box;
            width: 100%;
            padding: 10px;
            font: inherit;
        }

        .actions {
            display: grid;
            gap: 12px;
            margin-top: 24px;
        }
    </style>
</head>
<body>
    <main>
        <h1>BOOKLOG 로그인</h1>

        <form>
            <div class="field">
                <label for="id">아이디</label>
                <input id="id" name="id" type="text" autocomplete="username" required>
            </div>

            <div class="field">
                <label for="password">비밀번호</label>
                <input id="password" name="password" type="password"
                       autocomplete="current-password" required>
            </div>

            <label>
                <input name="rememberMe" type="checkbox">
                로그인 상태 유지
            </label>

            <div class="actions">
                <button type="button" disabled>로그인</button>
                <button type="button" disabled>회원가입</button>
            </div>
        </form>
    </main>
</body>
</html>