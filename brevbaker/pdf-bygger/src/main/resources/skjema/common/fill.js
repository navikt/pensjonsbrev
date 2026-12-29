(() => {
    const SAFETY = 0.995;
    const CARET = 1;
    const EPSILON = 0.01;
    const MESSAGE = "Teksten får ikke plass i feltet";
    const SELECTOR = 'input.skjema-input[data-type="text"], textarea.skjema-input';
    const context = document.createElement("canvas").getContext("2d");
    const accepted = new WeakMap();

    const minScale = (input) => {
        const value = parseFloat(getComputedStyle(input).getPropertyValue("--skjema-min-font-scale"));
        return Number.isFinite(value) ? value : 0.75;
    };

    const measure = (input, style, size) => {
        context.font = `${style.fontStyle} ${style.fontWeight} ${size}px ${style.fontFamily}`;
        if ("letterSpacing" in context) context.letterSpacing = style.letterSpacing;
        const indent = parseFloat(style.textIndent) || 0;
        return Math.max(0, ...input.value.split("\n").map((line, i) => context.measureText(line).width + (i === 0 ? indent : 0)));
    };

    const fit = (input) => {
        input.style.fontSize = "";
        const style = getComputedStyle(input);
        const base = parseFloat(style.fontSize);
        const available = input.clientWidth - parseFloat(style.paddingLeft) - parseFloat(style.paddingRight) - CARET;
        const needed = measure(input, style, base);
        const min = base * minScale(input);
        let size = base;
        if (needed > available) size = Math.max(min, (base * available * SAFETY) / needed);
        if (size < base) input.style.fontSize = `${size}px`;
        const maxLines = parseInt(input.dataset.maxLines || input.getAttribute("rows") || "1", 10);
        const extraLines = Math.max(0, input.value.split("\n").length - maxLines);
        const overflow = extraLines * available + Math.max(0, measure(input, style, size) - available);
        input.setCustomValidity(overflow > 0 ? MESSAGE : "");
        input.scrollLeft = 0;
        input.scrollTop = 0;
        return overflow;
    };

    const onInput = (input) => {
        const overflow = fit(input);
        const previous = accepted.get(input);
        if (previous && overflow > previous.overflow + EPSILON) {
            const caret = Math.max(0, input.selectionStart - (input.value.length - previous.value.length));
            input.value = previous.value;
            input.setSelectionRange(caret, caret);
            fit(input);
            return;
        }
        accepted.set(input, { value: input.value, overflow });
    };

    const fitAll = () =>
        document.querySelectorAll(SELECTOR).forEach((input) => accepted.set(input, { value: input.value, overflow: fit(input) }));

    document.addEventListener("input", (event) => {
        if (event.target.matches?.(SELECTOR)) onInput(event.target);
    });
    if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", fitAll);
    else fitAll();
    document.fonts?.ready.then(fitAll);
})();
