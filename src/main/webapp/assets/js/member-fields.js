"use strict";

function validateMemberFields(form) {
    const fields = form.elements;
    const messages = [
        [fields.namedItem("fullName"), value => {
            const length = Array.from(value.trim()).length;
            return length >= 1 && length <= 50;
        }, "이름을 1~50자로 입력해 주세요."],
        [fields.namedItem("nickname"), value => {
            const length = Array.from(value.trim()).length;
            return length >= 2 && length <= 20;
        }, "닉네임은 2~20자로 입력해 주세요."],
        [fields.namedItem("email"), value => {
            const email = value.trim();
            return Array.from(email).length <= 254
                    && /^[^\s@]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+$/u.test(email);
        }, "올바른 이메일을 입력해 주세요."],
        [fields.namedItem("phoneNo"), value => {
            const phone = value.trim();
            return phone === "" || /^[0-9]{7,15}$/.test(phone.replaceAll("-", ""));
        }, "전화번호는 하이픈을 제외하고 숫자 7~15자리로 입력해 주세요."]
    ];

    for (const [field, isValid, invalidMessage] of messages) {
        const output = document.getElementById(field.id + "-format-error");
        const message = field.value !== "" && !isValid(field.value) ? invalidMessage : "";
        if (output.textContent !== message) {
            output.textContent = message;
        }
        field.setCustomValidity(message);
    }
}
