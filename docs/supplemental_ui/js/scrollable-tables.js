{
    const observer = new ResizeObserver((entries) => {
        for (const { target } of entries) {
            const container = target.closest(".tablecontainer");
            container.tabIndex = container.scrollWidth > container.clientWidth ? 0 : -1;
        }
    });

    for (const table of document.querySelectorAll(".doc table.tableblock")) {
        let container = table.parentElement;
        if (!container.classList.contains("tablecontainer")) {
            container = document.createElement("div");
            container.className = "tablecontainer";
            table.before(container);
            container.append(table);
        }
        observer.observe(container);
        observer.observe(table);
    }
}
