(function () {
  "use strict";

  const STORAGE_KEY = "easyDoctorTheme";
  const media = window.matchMedia("(prefers-color-scheme: dark)");

  function storedTheme() {
    try {
      const value = localStorage.getItem(STORAGE_KEY);
      return value === "dark" || value === "light" ? value : null;
    } catch (error) {
      return null;
    }
  }

  function apply(theme, persist) {
    const value = theme === "dark" ? "dark" : "light";
    document.documentElement.dataset.theme = value;
    document.documentElement.style.colorScheme = value;
    if (persist) {
      try { localStorage.setItem(STORAGE_KEY, value); } catch (error) { }
    }
    window.dispatchEvent(new CustomEvent("easydoctor:themechange", { detail: { theme: value } }));
    return value;
  }

  const initial = apply(storedTheme() || (media.matches ? "dark" : "light"), false);
  window.EasyDoctorTheme = {
    current: function () { return document.documentElement.dataset.theme || initial; },
    set: function (theme) { return apply(theme, true); },
    toggle: function () { return apply(this.current() === "dark" ? "light" : "dark", true); }
  };

  media.addEventListener("change", function (event) {
    if (!storedTheme()) apply(event.matches ? "dark" : "light", false);
  });
}());
