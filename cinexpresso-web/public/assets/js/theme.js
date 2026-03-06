(() => {
    const key = "cx_theme";
    const root = document.documentElement;
    const btn = document.querySelector("[data-theme-toggle]");

    // Dark mode par défaut (si rien en storage)
    const saved = localStorage.getItem(key);
    if (saved === "light" || saved === "dark") root.dataset.theme = saved;
    else root.dataset.theme = "dark";

    if (btn) {
        btn.addEventListener("click", () => {
            const next = root.dataset.theme === "dark" ? "light" : "dark";
            root.dataset.theme = next;
            localStorage.setItem(key, next);
        });
    }
})();
