(function () {
  "use strict";

  const navigationItems = [
    ["index.html", "Home"],
    ["chi-siamo.html", "Chi siamo"],
    ["contatti.html", "Contatti"],
    ["prenota.html", "Prenota una visita"],
    ["prenotazione.html", "La mia prenotazione"],
    ["admin.html", "Area personale"]
  ];

  function currentPage() {
    const page = window.location.pathname.split("/").pop();
    return page === "registrazione.html" ? "admin.html" : page || "index.html";
  }

  function isOfficeOpen(date) {
    const parts = new Intl.DateTimeFormat("en-GB", {
      timeZone: "Europe/Rome",
      weekday: "short",
      hour: "2-digit",
      minute: "2-digit",
      hourCycle: "h23"
    }).formatToParts(date);
    const values = Object.fromEntries(parts.map(function (part) { return [part.type, part.value]; }));
    const minutes = Number(values.hour) * 60 + Number(values.minute);
    if (["Mon", "Tue", "Wed", "Thu", "Fri"].includes(values.weekday)) return minutes >= 480 && minutes < 1080;
    if (values.weekday === "Sat") return minutes >= 480 && minutes < 780;
    return false;
  }

  class SiteNavbar extends HTMLElement {
    connectedCallback() {
      const activePage = currentPage();
      const links = navigationItems.map(function (item) {
        const current = item[0] === activePage ? ' aria-current="page"' : "";
        return '<a href="' + item[0] + '"' + current + ">" + item[1] + "</a>";
      }).join("");

      this.innerHTML = `
        <header class="site-header">
          <div class="container header-inner">
            <a class="brand" href="index.html" aria-label="Easy Doctor, home">
              <span class="brand-logo-frame"><img class="brand-logo" src="resources/logo.png" alt="Easy Doctor"></span>
            </a>
            <button class="nav-toggle" type="button" aria-expanded="false" aria-controls="main-navigation">
              <span class="nav-toggle-icon" aria-hidden="true"></span>
              <span class="nav-toggle-label">Menu</span>
            </button>
            <nav id="main-navigation" class="main-nav" aria-label="Navigazione principale">${links}</nav>
            <div class="header-actions"></div>
          </div>
        </header>`;
      queueMicrotask(() => this.updateOfficeStatus());
      this.officeStatusTimer = window.setInterval(this.updateOfficeStatus.bind(this), 60000);
    }

    disconnectedCallback() {
      window.clearInterval(this.officeStatusTimer);
    }

    updateOfficeStatus() {
      const status = document.querySelector("[data-office-status]");
      const label = document.querySelector("[data-office-state]");
      if (!label) return;
      const open = isOfficeOpen(new Date());
      status?.classList.toggle("is-closed", !open);
      label.textContent = open ? "Segreteria aperta" : "Segreteria chiusa";
    }
  }

  class SiteFooter extends HTMLElement {
    connectedCallback() {
      this.innerHTML = `
        <footer class="clinic-footer" data-reveal><div class="footer-inner"><section class="footer-desk"><h2>La segreteria</h2><span data-office-state></span><a href="mailto:info@easydoctor.it">info@easydoctor.it</a><a href="tel:+390815550180">081 555 0180</a></section><section><h3>Il centro</h3><a href="index.html">Home</a><a href="chi-siamo.html">Chi siamo</a><a href="contatti.html">Contatti</a></section><section><h3>Per i pazienti</h3><a href="prenota.html">Prenota una visita</a><a href="prenotazione.html">La mia prenotazione</a><a href="admin.html#referti">Referti</a></section><section><h3>Le sedi</h3><p>Napoli Centro<br>Via delle Magnolie 18</p><p>Vomero<br>Corso Europa 42</p></section></div></footer>`;
    }
  }

  customElements.define("site-navbar", SiteNavbar);
  customElements.define("site-footer", SiteFooter);
}());
