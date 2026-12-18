(function () {
  const status = document.getElementById("doctors-status");
  const list = document.getElementById("doctors-list");

  function doctorCard(doctor) {
    const card = EasyDoctor.createElement("article", "clinic-doctor");
    const specialty = EasyDoctor.createElement("p", "doctor-specialty", doctor.specialty || "Visita specialistica");
    const name = EasyDoctor.createElement("h3", "", doctor.name || "Medico");
    const bio = EasyDoctor.createElement("p", "doctor-bio", doctor.bio || "Consulta gli orari disponibili e prenota la tua visita.");
    const center = EasyDoctor.createElement("p", "doctor-center", EasyDoctor.medicalCenterLabel(doctor));
    const fee = EasyDoctor.createElement("p", "doctor-fee", "Visita da " + EasyDoctor.formatCurrency(doctor.consultationFee));
    const link = EasyDoctor.createElement("a", "button button-secondary", "Vedi disponibilità");
    link.href = "prenota.html?specialization=" + encodeURIComponent(doctor.specialization) + "&doctorId=" + encodeURIComponent(doctor.id);
    link.setAttribute("aria-label", "Vedi la disponibilità di " + (doctor.name || "questo medico"));
    if (!document.querySelector(".catalog")) {
      const photos = {
        "Dott.ssa Giulia Bianchi": "photo-1559839734-2b71ea197ec2",
        "Dott. Marco Rossi": "photo-1612349317150-e413f6a5b16d",
        "Dott.ssa Elena Conti": "photo-1594824476967-48c8b964273f"
      };
      const photo = EasyDoctor.createElement("img", "staff-photo");
      photo.src = photos[doctor.name] ? "resources/professionisti/" + photos[doctor.name] + ".jpg" : "resources/background-images/doctor.jpg";
      photo.alt = "";
      photo.loading = "lazy";
      card.append(photo, name, specialty, link);
      return card;
    }
    const identity = EasyDoctor.createElement("div", "doctor-identity");
    const details = EasyDoctor.createElement("div", "doctor-info");
    const actions = EasyDoctor.createElement("div", "doctor-actions");
    identity.append(specialty, name);
    details.append(bio, center);
    actions.append(fee, link);
    card.append(identity, details, actions);
    return card;
  }

  function showRetry(message) {
    EasyDoctor.setStatus(status, "error", message);
    const retry = EasyDoctor.createElement("button", "text-button", "Riprova");
    retry.type = "button";
    retry.addEventListener("click", loadDoctors);
    status.append(document.createTextNode(" "), retry);
  }

  async function loadDoctors() {
    list.replaceChildren();
    EasyDoctor.setStatus(status, "loading", "Caricamento dei medici in corso…");
    try {
      const data = await EasyDoctor.request("/api/public/doctors");
      const doctors = EasyDoctor.asList(data);
      if (!doctors.length) {
        EasyDoctor.setStatus(status, "info", "Al momento non ci sono medici disponibili per la prenotazione.");
        return;
      }
      doctors.forEach(function (doctor) { list.append(doctorCard(doctor)); });
      EasyDoctor.observeReveals(list.children);
      EasyDoctor.setStatus(status, "", "");
    } catch (error) {
      showRetry(EasyDoctor.errorMessage(error, "Non è stato possibile caricare i medici."));
    }
  }

  function centerCard(center, doctors) {
    const article = EasyDoctor.createElement("article", "center-map-card");
    const heading = EasyDoctor.createElement("h3", "", center.name);
    const address = EasyDoctor.createElement("a", "center-map-address", center.address);
    address.href = "https://www.openstreetmap.org/search?query=" + encodeURIComponent(center.address);
    address.target = "_blank";
    address.rel = "noopener noreferrer";
    const specialties = EasyDoctor.createElement("p", "center-map-specialties",
      EasyDoctor.staffedSpecializations(doctors.filter(doctor => doctor.medicalCenter.id === center.id))
        .map(item => item.label).join(" · "));
    const actions = EasyDoctor.createElement("div", "center-map-actions");
    if (center.phone) {
      const phone = EasyDoctor.createElement("a", "center-phone", center.phone);
      phone.href = "tel:" + center.phone.replace(/[^+\d]/g, "");
      actions.prepend(phone);
    }
    article.append(heading, address, specialties, actions);
    return article;
  }

  function selectCenter(center) {
    const directions = EasyDoctor.createElement("a", "text-link", "Indicazioni stradali ↗");
    directions.href = "https://www.google.com/maps/dir/?api=1&destination=" +
      encodeURIComponent(center.latitude + "," + center.longitude);
    directions.target = "_blank";
    directions.rel = "noopener noreferrer";
    document.getElementById("map-detail").replaceChildren(
      EasyDoctor.createElement("h3", "", center.name),
      EasyDoctor.createElement("p", "", center.address), directions);
  }

  function offlineMap(element, centers) {
    element.replaceChildren();
    element.classList.add("offline-map");
    centers.forEach(function (center, index) {
      const latitude = Number(center.latitude) * Math.PI / 180;
      const x = ((Number(center.longitude) + 180) / 360 * 16384 - 8839) / 3;
      const y = ((1 - Math.asinh(Math.tan(latitude)) / Math.PI) / 2 * 16384 - 6151) / 2;
      if (x < 0 || x > 1 || y < 0 || y > 1) return;
      const pin = EasyDoctor.createElement("button", "offline-pin", "+");
      pin.type = "button";
      pin.setAttribute("aria-label", center.name);
      pin.title = center.name;
      pin.setAttribute("aria-pressed", String(index === 0));
      pin.style.left = x * 100 + "%";
      pin.style.top = y * 100 + "%";
      pin.addEventListener("click", function () {
        element.querySelectorAll(".offline-pin").forEach(other => other.setAttribute("aria-pressed", String(other === pin)));
        selectCenter(center);
      });
      element.append(pin);
    });
    const credit = EasyDoctor.createElement("a", "map-credit", "© OpenStreetMap contributors");
    credit.href = "https://www.openstreetmap.org/copyright";
    element.append(credit);
  }

  async function loadCentersMap() {
    const mapElement = document.getElementById("centers-map");
    const listElement = document.getElementById("centers-map-list");
    const mapStatus = document.getElementById("centers-map-status");
    try {
      const [centerData, doctorData] = await Promise.all([
        EasyDoctor.request("/api/public/medical-centers"),
        EasyDoctor.request("/api/public/doctors").catch(() => [])
      ]);
      const centers = EasyDoctor.asList(centerData);
      const doctors = EasyDoctor.asList(doctorData);
      listElement.replaceChildren();
      centers.forEach(function (center) { listElement.append(centerCard(center, doctors)); });
      EasyDoctor.observeReveals(listElement.children);
      const located = centers.filter(function (center) {
        return center.latitude != null && center.longitude != null &&
          Number.isFinite(Number(center.latitude)) && Number.isFinite(Number(center.longitude));
      });
      if (located.length) selectCenter(located[0]);
      const leafletStyle = document.querySelector('link[href*="leaflet.css"]');
      if (located.length && (!window.L || !leafletStyle?.sheet)) {
        offlineMap(mapElement, located);
        return;
      }
      if (!located.length) {
        mapElement.classList.add("is-unavailable");
        mapElement.textContent = "La mappa interattiva non è disponibile. Usa i link delle sedi per aprire gli indirizzi.";
        EasyDoctor.setStatus(mapStatus, located.length ? "info" : "error", located.length ? "Mappa non caricata: consulta l’elenco delle sedi." : "Coordinate dei centri non disponibili.");
        return;
      }

      const map = window.L.map(mapElement, { scrollWheelZoom: false }).setView([40.8518, 14.255], 12);
      const tiles = window.L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
        maxZoom: 19,
        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
      }).addTo(map);
      tiles.once("tileerror", function () {
        map.remove();
        offlineMap(mapElement, located);
      });
      const bounds = [];
      located.forEach(function (center) {
        const coordinates = [Number(center.latitude), Number(center.longitude)];
        bounds.push(coordinates);
        const marker = window.L.marker(coordinates, {
          title: center.name,
          icon: window.L.divIcon({ className: "center-map-marker", html: '<span aria-hidden="true">+</span>', iconSize: [34, 34], iconAnchor: [17, 34] })
        }).addTo(map);
        const popup = EasyDoctor.createElement("div", "map-popup");
        popup.append(EasyDoctor.createElement("strong", "", center.name), document.createElement("br"),
          document.createTextNode(center.address));
        if (center.phone) popup.append(document.createElement("br"), document.createTextNode(center.phone));
        marker.bindPopup(popup).on("popupopen", () => selectCenter(center));
      });
      if (bounds.length > 1) map.fitBounds(bounds, { padding: [48, 48], maxZoom: 14 });
      EasyDoctor.setStatus(mapStatus, "", "");
    } catch (error) {
      mapElement.classList.add("is-unavailable");
      mapElement.textContent = "Non è stato possibile caricare la mappa dei centri.";
      EasyDoctor.setStatus(mapStatus, "error", EasyDoctor.errorMessage(error, "Centri non disponibili."));
    }
  }

  if (list) loadDoctors();
  if (document.getElementById("centers-map")) loadCentersMap();
}());
