(() => {
    const key = "tripcraft.theme";
    const root = document.documentElement;
    let preference;

    try {
        preference = localStorage.getItem(key);
    } catch {
        // Keep the system theme when storage is unavailable.
    }

    function applyTheme(value) {
        if (value === "dark" || value === "light") {
            root.dataset.theme = value;
        } else {
            delete root.dataset.theme;
        }
    }

    applyTheme(preference);
    root.dataset.themeControls = "";

    document.addEventListener("DOMContentLoaded", () => {
        const selector = document.getElementById("site-theme");
        if (!selector) {
            return;
        }
        selector.value = root.dataset.theme || "system";
        selector.closest(".theme-picker").hidden = false;
        selector.addEventListener("change", () => {
            applyTheme(selector.value);
            try {
                if (selector.value === "system") {
                    localStorage.removeItem(key);
                } else {
                    localStorage.setItem(key, selector.value);
                }
            } catch {
                // The chosen theme still applies for the current page.
            }
        });
    });
})();
