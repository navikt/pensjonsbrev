(() => {
    const SELECTOR = ".skjema-input, .skjema-value";
    const MESSAGE = "Teksten får ikke plass i feltet";
    const TOLERANCE = 1;

    const fitsWidth = (element) => element.scrollWidth <= element.clientWidth + TOLERANCE;

    const fit = (element) => {
        element.style.fontSize = "";
        const style = getComputedStyle(element);
        if (!fitsWidth(element)) {
            const minScale = parseFloat(style.getPropertyValue("--skjema-min-font-scale"));
            const scale = Math.max(minScale, element.clientWidth / element.scrollWidth);
            element.style.fontSize = `${parseFloat(style.fontSize) * scale}px`;
        }
        if (element.matches("input, textarea")) {
            const tooManyLines = element.rows !== undefined && element.value.split("\n").length > element.rows;
            element.setCustomValidity(tooManyLines || !fitsWidth(element) ? MESSAGE : "");
        }
    };

    const fitAll = () => document.querySelectorAll(SELECTOR).forEach(fit);

    document.addEventListener("input", (event) => {
        if (event.target.matches(SELECTOR)) fit(event.target);
    });
    fitAll();
    document.fonts.ready.then(fitAll);
})();
