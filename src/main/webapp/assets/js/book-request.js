(() => {
    "use strict";

    const form = document.querySelector("[data-book-request-form]");
    if (form === null) {
        return;
    }
    const submit = form.querySelector('button[type="submit"]');
    const inputs = form.elements;
    const cover = inputs.namedItem("cover");
    const coverError = document.getElementById("request-cover-error");
    const coverMessage = "5MB 이하의 JPG 또는 PNG 이미지 한 장을 선택해 주세요.";
    const maxCoverBytes = 5 * 1024 * 1024;

    const invalidCover = () => {
        const [file] = cover.files;
        return cover.files.length > 1 || (file !== undefined
            && (file.size === 0 || file.size > maxCoverBytes || !/\.(?:jpe?g|png)$/i.test(file.name)));
    };

    cover.addEventListener("change", () => {
        const invalid = invalidCover();
        coverError.textContent = invalid ? coverMessage : "";
        coverError.hidden = !invalid;
        cover.setAttribute("aria-invalid", String(invalid));
    });

    const updateSubmit = () => {
        const title = inputs.namedItem("title").value.trim();
        const author = inputs.namedItem("author").value.trim();
        const publisher = inputs.namedItem("publisher").value.trim();
        const isbn = inputs.namedItem("isbn13").value.trim();
        const reason = inputs.namedItem("reason").value.trim();
        submit.disabled = title.length === 0 || title.length > 200
            || author.length === 0 || author.length > 100 || publisher.length > 100
            || (isbn.length > 0 && !/^[0-9]{13}$/.test(isbn)) || reason.length === 0 || invalidCover();
    };

    form.addEventListener("input", updateSubmit);
    window.addEventListener("pageshow", updateSubmit);
    updateSubmit();
})();
