const mobileMenu = document.querySelector(".mobile-menu");

if (mobileMenu) {
    mobileMenu.addEventListener("keydown", (event) => {
        if (event.key === "Escape" && mobileMenu.open) {
            mobileMenu.open = false;
            mobileMenu.querySelector("summary").focus();
        }
    });

    mobileMenu.addEventListener("click", (event) => {
        const link = event.target.closest("a");
        if (!link || !link.hash || link.pathname !== location.pathname) {
            return;
        }

        const section = document.getElementById(link.hash.slice(1));
        if (section) {
            mobileMenu.open = false;
            section.tabIndex = -1;
            section.focus({ preventScroll: true });
        }
    });
}
