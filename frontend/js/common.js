(function () {
  "use strict";

  const API_BASE = window.EASY_DOCTOR_API_BASE
    || new URLSearchParams(window.location.search).get("apiBase")
    || "http://localhost:8080";
  let currentAccount = null;
  let authReady;
  let revealObserver;

  class ApiError extends Error {
    constructor(message, status, data) {
      super(message);
      this.name = "ApiError";
      this.status = status;
      this.data = data;
    }
  }

  async function request(path, options) {
    const settings = options || {};
    const headers = new Headers(settings.headers || {});
    if (settings.body && typeof settings.body === "string" && !headers.has("Content-Type")) {
      headers.set("Content-Type", "application/json");
    }
    let response;
    try {
      response = await fetch(API_BASE + path, Object.assign({ credentials: "include" }, settings, { headers: headers }));
    } catch (error) {
      throw new ApiError("Il servizio non è raggiungibile.", 0, null);
    }
    const contentType = response.headers.get("content-type") || "";
    let data = null;
    if (response.status !== 204) {
      try {
        data = contentType.includes("application/json") ? await response.json() : await response.text();
      } catch (error) {
        data = null;
      }
    }
    if (!response.ok) {
      const message = data && typeof data === "object" && data.message
        ? data.message
        : typeof data === "string" && data.trim() ? data.trim() : "Operazione non riuscita.";
      throw new ApiError(message, response.status, data);
    }
    return data;
  }

  function staffedSpecializations(doctors) {
    const labels = new Map(doctors.map(doctor => [doctor.specialization, doctor.specialty]));
    return Array.from(labels, ([code, label]) => ({ code, label }))
      .sort((a, b) => a.label.localeCompare(b.label, "it"));
  }

  function accountMenu(header) {
    let wrapper = header.querySelector("[data-account-menu]");
    if (wrapper) return wrapper;
    wrapper = createElement("div", "account-menu");
    wrapper.dataset.accountMenu = "";
    wrapper.hidden = true;
    wrapper.innerHTML = `
      <button class="account-toggle" type="button" aria-label="Area personale" aria-expanded="false" aria-haspopup="true">
        <svg class="account-icon" aria-hidden="true" viewBox="0 0 24 24" focusable="false">
          <path d="M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8Zm7 8a7 7 0 0 0-14 0" />
        </svg>
        <span>Area personale</span>
        <svg class="account-chevron" aria-hidden="true" viewBox="0 0 20 20" focusable="false">
          <path d="m5.5 7.5 4.5 4.5 4.5-4.5" />
        </svg>
      </button>
      <div class="account-dropdown" role="menu" hidden>
        <a href="admin.html" role="menuitem">Area personale</a>
        <button type="button" role="menuitem" data-account-logout>Esci</button>
      </div>`;
    header.querySelector(".header-actions").append(wrapper);
    const toggle = wrapper.querySelector(".account-toggle");
    const dropdown = wrapper.querySelector(".account-dropdown");
    function close() {
      toggle.setAttribute("aria-expanded", "false");
      dropdown.hidden = true;
    }
    toggle.addEventListener("click", function () {
      const open = toggle.getAttribute("aria-expanded") !== "true";
      toggle.setAttribute("aria-expanded", String(open));
      dropdown.hidden = !open;
    });
    wrapper.querySelector("[data-account-logout]").addEventListener("click", async function () {
      close();
      try { await logout(); } catch (error) { }
    });
    document.addEventListener("click", function (event) {
      if (!wrapper.contains(event.target)) close();
    });
    document.addEventListener("keydown", function (event) {
      if (event.key === "Escape") close();
    });
    return wrapper;
  }

  function updateAuthUi(account) {
    const root = document.documentElement;
    root.classList.add("auth-ready");
    root.classList.toggle("auth-authenticated", Boolean(account));
    root.classList.toggle("auth-can-book", Boolean(account && account.role === "USER"));
    const routes = {
      DOCTOR: ["admin.html#availability-title", "Apri il calendario ↗"],
      ADMIN: ["admin.html#admin-appointments-title", "Gestisci gli appuntamenti ↗"]
    };
    document.querySelectorAll("[data-home-booking]").forEach(function (link) {
      const [url, label] = routes[account?.role] || ["prenota.html", link.dataset.homeBooking];
      link.href = url;
      (link.querySelector("strong") || link).textContent = label;
    });
    document.querySelectorAll(".topbar-account-link").forEach(function (link) {
      link.hidden = Boolean(account);
    });
    document.querySelectorAll(".header-inner").forEach(function (header) {
      const menu = accountMenu(header);
      menu.hidden = !account;
    });
  }

  function setCurrentAccount(account) {
    currentAccount = account || null;
    updateAuthUi(currentAccount);
    window.dispatchEvent(new CustomEvent("easydoctor:authchange", { detail: currentAccount }));
    return currentAccount;
  }

  async function refreshSession() {
    try {
      return setCurrentAccount(await request("/api/account/me"));
    } catch (error) {
      if (error.status === 401 || error.status === 403 || error.status === 0) return setCurrentAccount(null);
      throw error;
    }
  }

  function whenAuthReady() {
    return authReady;
  }

  async function login(username, password) {
    const account = await request("/api/account/login", {
      method: "POST",
      body: JSON.stringify({ username: username, password: password })
    });
    return setCurrentAccount(account);
  }

  async function logout() {
    try {
      await request("/api/account/logout", { method: "POST" });
    } catch (error) {
      if (error.status !== 401) throw error;
    } finally {
      setCurrentAccount(null);
    }
  }

  async function authRequest(path, options) {
    await authReady;
    const account = currentAccount;
    if (!account) throw new ApiError("Accedi per continuare.", 401, null);
    try {
      return await request(path, options);
    } catch (error) {
      if (error.status === 401) setCurrentAccount(null);
      throw error;
    }
  }

  async function downloadReport(report) {
    await authReady;
    const account = currentAccount;
    if (!account) throw new ApiError("Accedi per visualizzare il referto.", 401, null);
    let response;
    try {
      response = await fetch(API_BASE + "/api/reports/" + encodeURIComponent(report.id), {
        credentials: "include"
      });
    } catch (error) {
      throw new ApiError("Il servizio non è raggiungibile.", 0, null);
    }
    if (!response.ok) {
      let data = null;
      try { data = await response.json(); } catch (error) { }
      throw new ApiError(data && data.message || "Referto non disponibile.", response.status, data);
    }
    const blob = await response.blob();
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = report.filename || "referto";
    document.body.append(link);
    link.click();
    link.remove();
    window.setTimeout(function () { URL.revokeObjectURL(url); }, 1000);
  }

  function errorMessage(error, fallback) {
    const fieldErrors = error && error.data && error.data.fieldErrors;
    if (fieldErrors && typeof fieldErrors === "object") {
      const details = Object.values(fieldErrors).flatMap(function (value) {
        return Array.isArray(value) ? value : [value];
      }).filter(Boolean).join(" ");
      if (details) return details;
    }
    return error && error.message || fallback || "Si è verificato un errore. Riprova.";
  }

  function setStatus(element, type, message) {
    const compact = element.classList.contains("compact");
    element.className = "status" + (compact ? " compact" : "") + (type ? " status-" + type : "");
    element.textContent = message || "";
    element.hidden = !message;
  }

  function createElement(tag, className, content) {
    const element = document.createElement(tag);
    if (className) element.className = className;
    if (content !== undefined && content !== null) element.textContent = String(content);
    return element;
  }

  function asList(data) {
    return Array.isArray(data) ? data : data && Array.isArray(data.content) ? data.content : [];
  }

  function parseDate(value) {
    if (!value) return null;
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? null : date;
  }

  function formatDateTime(value) {
    const date = parseDate(value);
    if (!date) return value || "—";
    return new Intl.DateTimeFormat("it-IT", {
      weekday: "short", day: "2-digit", month: "long", year: "numeric",
      hour: "2-digit", minute: "2-digit"
    }).format(date);
  }

  function formatTime(value) {
    const date = parseDate(value);
    return date ? new Intl.DateTimeFormat("it-IT", { hour: "2-digit", minute: "2-digit" }).format(date) : value || "—";
  }

  function formatCurrency(value) {
    const amount = Number(value);
    return new Intl.NumberFormat("it-IT", { style: "currency", currency: "EUR" })
      .format(Number.isFinite(amount) ? amount : 0);
  }

  function slotOf(value) { return value && value.slot ? value.slot : value || {}; }
  function doctorOf(value) { const slot = slotOf(value); return slot.doctor || value.doctor || {}; }
  function doctorName(value) { const slot = slotOf(value); const doctor = doctorOf(value); return slot.doctorName || doctor.name || value.doctorName || "Medico non indicato"; }
  function doctorSpecialty(value) { const slot = slotOf(value); const doctor = doctorOf(value); return slot.specialty || doctor.specialty || value.specialty || "—"; }
  function medicalCenterOf(value) { const doctor = doctorOf(value); return doctor.medicalCenter || value.medicalCenter || null; }
  function medicalCenterLabel(value) { const center = medicalCenterOf(value); return center ? center.name + " · " + center.address : "Centro non indicato"; }
  function slotStart(value) { const slot = slotOf(value); return slot.startAt || value.startAt || null; }
  function slotEnd(value) { const slot = slotOf(value); return slot.endAt || value.endAt || null; }
  function formatSlotDate(value) { const end = slotEnd(value); return formatDateTime(slotStart(value)) + (end ? " – " + formatTime(end) : ""); }

  function initials(name) {
    const words = String(name || "S").replace(/Dott\.ssa|Dott\.|Dr\.ssa|Dr\./gi, "").trim().split(/\s+/).filter(Boolean);
    return words.length ? (words[0][0] + (words.length > 1 ? words[words.length - 1][0] : "")).toUpperCase() : "S";
  }

  function normalizedStatus(status) { return String(status || "REQUESTED").toUpperCase(); }
  function statusLabel(status) {
    return ({ REQUESTED: "Da confermare", CONFIRMED: "Confermata", COMPLETED: "Completata", CANCELLED: "Annullata" })[normalizedStatus(status)] || status;
  }
  function statusClass(status) { return "badge-" + normalizedStatus(status).toLowerCase(); }
  function localToday() { const now = new Date(); return new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10); }

  function initializeTheme() {
    const controller = window.EasyDoctorTheme;
    if (!controller) return;
    const header = document.querySelector(".header-inner");
    if (!header) return;
    const logo = header.querySelector(".brand-logo");
    const button = createElement("button", "theme-toggle");
    button.type = "button";
    function render() {
      const theme = controller.current();
      if (logo) logo.src = theme === "dark" ? "resources/logo-dark.png" : "resources/logo.png";
      button.innerHTML = '<svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7"><circle cx="12" cy="12" r="8.5"/><path d="M12 3.5a8.5 8.5 0 0 1 0 17z" fill="currentColor" stroke="none"/></svg>';
      button.setAttribute("aria-label", theme === "dark" ? "Attiva tema chiaro" : "Attiva tema scuro");
      button.setAttribute("aria-pressed", String(theme === "dark"));
    }
    button.addEventListener("click", function () {
      controller.toggle();
    });
    window.addEventListener("easydoctor:themechange", render);
    header.querySelector(".header-actions").append(button);
    render();
  }

  function initializeNavigation() {
    const toggle = document.querySelector(".nav-toggle");
    const navigation = document.querySelector(".main-nav");
    if (!toggle || !navigation) return;
    function close() { toggle.setAttribute("aria-expanded", "false"); navigation.classList.remove("is-open"); }
    toggle.addEventListener("click", function () {
      const open = toggle.getAttribute("aria-expanded") !== "true";
      toggle.setAttribute("aria-expanded", String(open));
      navigation.classList.toggle("is-open", open);
    });
    navigation.addEventListener("click", function (event) { if (event.target.closest("a")) close(); });
    document.addEventListener("keydown", function (event) { if (event.key === "Escape") close(); });
    window.addEventListener("resize", function () { if (window.innerWidth > 860) close(); });
  }

  function initializeReveals() {
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches || !("IntersectionObserver" in window)) return;
    revealObserver = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        if (!entry.isIntersecting) return;
        entry.target.classList.add("is-revealed");
        revealObserver.unobserve(entry.target);
      });
    }, { rootMargin: "0px 0px -12px", threshold: 0.01 });
    observeReveals(document.querySelectorAll("[data-reveal]"));
  }

  function observeReveals(elements) {
    if (!revealObserver) return;
    Array.from(elements).forEach(function (element) {
      element.dataset.reveal = "";
      revealObserver.observe(element);
    });
  }

  function initializeBackToTop() {
    const button = createElement("button", "back-to-top");
    button.type = "button";
    button.setAttribute("aria-label", "Torna all'inizio della pagina");
    button.setAttribute("title", "Torna all'inizio");
    button.innerHTML = '<svg aria-hidden="true" viewBox="0 0 24 24" focusable="false"><path d="m6 14 6-6 6 6"/></svg>';
    document.body.append(button);

    function update() {
      button.classList.toggle("is-visible", window.scrollY > 420);
    }
    button.addEventListener("click", function () {
      window.scrollTo({ top: 0, behavior: document.body.classList.contains("admin-body") || window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "instant" : "smooth" });
    });
    window.addEventListener("scroll", update, { passive: true });
    update();
  }

  initializeTheme();
  initializeNavigation();
  initializeReveals();
  initializeBackToTop();
  authReady = refreshSession();

  window.EasyDoctor = {
    API_BASE, ApiError, request, authRequest, login, logout, whenAuthReady, staffedSpecializations,
    errorMessage, setStatus, createElement, asList, formatDateTime, formatTime, formatCurrency, doctorName, downloadReport,
    doctorSpecialty, medicalCenterOf, medicalCenterLabel, slotStart, slotEnd, formatSlotDate, initials, normalizedStatus,
    statusLabel, statusClass, localToday, observeReveals
  };
}());
