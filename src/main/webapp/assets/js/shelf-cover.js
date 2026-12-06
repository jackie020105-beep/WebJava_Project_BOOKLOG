(() => {
    "use strict";

    const selector = "img[data-shelf-cover]";
    document.addEventListener("error", event => {
        if (event.target instanceof HTMLImageElement && event.target.matches(selector)) {
            event.target.hidden = true;
        }
    }, true);

    // A cached failure may have occurred before this deferred script ran.
    document.querySelectorAll(selector).forEach(image => {
        if (image.complete && image.naturalWidth === 0) {
            image.hidden = true;
        }
    });
})();
