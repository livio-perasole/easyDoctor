(function () {
  "use strict";

  const specializationSelect = document.getElementById("specialization");
  const centerSelect = document.getElementById("medical-center");
  const doctorSelect = document.getElementById("doctor");
  const dateInput = document.getElementById("appointment-date");
  const centerSummary = document.getElementById("center-summary");
  const doctorsMessage = document.getElementById("doctors-message");
  const slotsHelp = document.getElementById("slots-help");
  const slotsStatus = document.getElementById("slots-status");
  const slotsList = document.getElementById("slots-list");
  const form = document.getElementById("booking-form");
  const submitButton = document.getElementById("booking-submit");
  const bookingMessage = document.getElementById("booking-message");
  const visitSection = document.getElementById("visit-section");
  const successPanel = document.getElementById("booking-success");
  const authRequired = document.getElementById("booking-auth-required");
  const query = new URLSearchParams(window.location.search);
  const requestedDoctorId = query.get("doctorId");
  const requestedSpecialization = query.get("specialization");
  let centers = [];
  let catalogDoctors = [];
  let currentDoctors = [];
  let selectedSlot = null;
  let slotsRequest = 0;

  dateInput.min = EasyDoctor.localToday();

  function option(value, label) {
    const item = EasyDoctor.createElement("option", "", label);
    item.value = value;
    return item;
  }

  function resetSlots(message) {
    selectedSlot = null;
    slotsList.replaceChildren();
    submitButton.disabled = true;
    slotsHelp.textContent = message || "Scegli centro, medico e data.";
    EasyDoctor.setStatus(slotsStatus, "", "");
  }

  function resetDoctor() {
    currentDoctors = [];
    doctorSelect.replaceChildren(option("", "Scegli prima il centro medico"));
    doctorSelect.disabled = true;
    dateInput.value = "";
    dateInput.disabled = true;
    document.getElementById("selected-doctor-fee").hidden = true;
    resetSlots();
  }

  function resetCenter() {
    centers = [];
    centerSelect.replaceChildren(option("", "Scegli prima la specializzazione"));
    centerSelect.disabled = true;
    centerSummary.hidden = true;
    resetDoctor();
  }

  function showCenter() {
    const center = centers.find(function (item) { return String(item.id) === centerSelect.value; });
    centerSummary.hidden = !center;
    document.getElementById("center-summary-name").textContent = center ? center.name : "";
    document.getElementById("center-summary-address").textContent = center ? center.address : "";
  }

  function slotOption(slot, index) {
    const wrapper = EasyDoctor.createElement("div", "slot-option");
    const input = EasyDoctor.createElement("input");
    const id = "slot-" + index;
    input.type = "radio";
    input.name = "slot";
    input.value = slot.id;
    input.id = id;
    const label = EasyDoctor.createElement("label", "",
      EasyDoctor.formatTime(slot.startAt) + " – " + EasyDoctor.formatTime(slot.endAt));
    label.htmlFor = id;
    input.addEventListener("change", function () {
      selectedSlot = slot;
      submitButton.disabled = false;
      EasyDoctor.setStatus(bookingMessage, "", "");
    });
    wrapper.append(input, label);
    return wrapper;
  }

  async function loadSlots() {
    if (!doctorSelect.value || !dateInput.value) {
      resetSlots("Scegli un medico e una data per vedere gli orari.");
      return;
    }
    const requestId = ++slotsRequest;
    resetSlots("Orari per la data selezionata.");
    EasyDoctor.setStatus(slotsStatus, "loading", "Ricerca degli orari disponibili…");
    try {
      const params = new URLSearchParams({ doctorId: doctorSelect.value, date: dateInput.value });
      const slots = EasyDoctor.asList(await EasyDoctor.request("/api/public/slots?" + params));
      if (requestId !== slotsRequest) return;
      if (!slots.length) {
        EasyDoctor.setStatus(slotsStatus, "info", "Nessun orario disponibile in questa data. Prova un altro giorno.");
        return;
      }
      slots.forEach(function (slot, index) { slotsList.append(slotOption(slot, index)); });
      EasyDoctor.setStatus(slotsStatus, "", "");
    } catch (error) {
      if (requestId === slotsRequest) EasyDoctor.setStatus(slotsStatus, "error", EasyDoctor.errorMessage(error));
    }
  }

  async function loadDoctors(preselectId) {
    resetDoctor();
    if (!centerSelect.value) return;
    EasyDoctor.setStatus(doctorsMessage, "loading", "Caricamento dei medici del centro…");
    try {
      const params = new URLSearchParams({ specialization: specializationSelect.value,
        medicalCenterId: centerSelect.value });
      currentDoctors = EasyDoctor.asList(await EasyDoctor.request("/api/public/doctors?" + params));
      doctorSelect.replaceChildren(option("", currentDoctors.length ? "Seleziona un medico" : "Nessun medico disponibile"));
      currentDoctors.forEach(function (doctor) {
        doctorSelect.append(option(doctor.id, doctor.name + " · " + EasyDoctor.formatCurrency(doctor.consultationFee)));
      });
      doctorSelect.disabled = !currentDoctors.length;
      EasyDoctor.setStatus(doctorsMessage, currentDoctors.length ? "" : "info",
        currentDoctors.length ? "" : "Non ci sono medici attivi per questa specializzazione nel centro scelto.");
      if (preselectId && currentDoctors.some(function (doctor) { return String(doctor.id) === String(preselectId); })) {
        doctorSelect.value = preselectId;
        dateInput.disabled = false;
        showSelectedDoctorFee();
      }
    } catch (error) {
      EasyDoctor.setStatus(doctorsMessage, "error", EasyDoctor.errorMessage(error, "Impossibile caricare i medici."));
    }
  }

  async function loadCenters(preselectCenterId, preselectDoctorId) {
    resetCenter();
    if (!specializationSelect.value) return;
    EasyDoctor.setStatus(doctorsMessage, "loading", "Ricerca dei centri che offrono la specializzazione…");
    try {
      const byId = new Map();
      catalogDoctors.filter(doctor => doctor.specialization === specializationSelect.value)
        .forEach(doctor => byId.set(doctor.medicalCenter.id, doctor.medicalCenter));
      centers = Array.from(byId.values()).sort((a, b) => a.name.localeCompare(b.name, "it"));
      centerSelect.replaceChildren(option("", centers.length ? "Seleziona un centro medico" : "Nessun centro disponibile"));
      centers.forEach(function (center) { centerSelect.append(option(center.id, center.name + " · " + center.address)); });
      centerSelect.disabled = !centers.length;
      EasyDoctor.setStatus(doctorsMessage, centers.length ? "" : "info",
        centers.length ? "" : "Nessun centro offre al momento questa specializzazione.");
      if (preselectCenterId && centers.some(function (center) { return String(center.id) === String(preselectCenterId); })) {
        centerSelect.value = preselectCenterId;
        showCenter();
        await loadDoctors(preselectDoctorId);
      }
    } catch (error) {
      EasyDoctor.setStatus(doctorsMessage, "error", EasyDoctor.errorMessage(error, "Impossibile caricare i centri."));
    }
  }

  async function initializeCatalog() {
    EasyDoctor.setStatus(doctorsMessage, "loading", "Caricamento delle specializzazioni…");
    try {
      catalogDoctors = EasyDoctor.asList(await EasyDoctor.request("/api/public/doctors"));
      const specializations = EasyDoctor.staffedSpecializations(catalogDoctors);
      specializationSelect.replaceChildren(option("", "Seleziona una specializzazione"));
      specializations.forEach(function (item) { specializationSelect.append(option(item.code, item.label)); });
      specializationSelect.disabled = !specializations.length;
      EasyDoctor.setStatus(doctorsMessage, specializations.length ? "" : "info",
        specializations.length ? "" : "Nessuna specializzazione disponibile.");
      if (requestedDoctorId) {
        const requested = catalogDoctors.find(function (doctor) { return String(doctor.id) === requestedDoctorId; });
        if (requested && requested.medicalCenter) {
          specializationSelect.value = requested.specialization;
          await loadCenters(requested.medicalCenter.id, requested.id);
          return;
        }
      }
      if (requestedSpecialization && specializations.some(function (item) { return item.code === requestedSpecialization; })) {
        specializationSelect.value = requestedSpecialization;
        await loadCenters();
      }
    } catch (error) {
      specializationSelect.replaceChildren(option("", "Catalogo non disponibile"));
      EasyDoctor.setStatus(doctorsMessage, "error", EasyDoctor.errorMessage(error, "Impossibile caricare il catalogo."));
    }
  }

  function prefillUser(account) {
    document.getElementById("patient-name").value = account.displayName || "";
    document.getElementById("patient-email").value = account.email || "";
    document.getElementById("patient-phone").value = account.phone || "";
    document.getElementById("patient-name").readOnly = true;
    document.getElementById("patient-email").readOnly = true;
  }

  specializationSelect.addEventListener("change", function () {
    resetCenter();
    if (specializationSelect.value) loadCenters();
    else EasyDoctor.setStatus(doctorsMessage, "", "");
  });
  centerSelect.addEventListener("change", function () {
    showCenter();
    resetDoctor();
    if (centerSelect.value) loadDoctors();
  });
  doctorSelect.addEventListener("change", function () {
    dateInput.value = "";
    dateInput.disabled = !doctorSelect.value;
    showSelectedDoctorFee();
    resetSlots(doctorSelect.value ? "Scegli una data per vedere gli orari." : "Scegli un medico.");
  });

  function showSelectedDoctorFee() {
    const doctor = currentDoctors.find(function (item) { return String(item.id) === doctorSelect.value; });
    const element = document.getElementById("selected-doctor-fee");
    element.hidden = !doctor;
    element.textContent = doctor ? "Costo della visita: " + EasyDoctor.formatCurrency(doctor.consultationFee) : "";
  }
  dateInput.addEventListener("change", loadSlots);

  form.addEventListener("submit", async function (event) {
    event.preventDefault();
    if (!selectedSlot) {
      EasyDoctor.setStatus(bookingMessage, "error", "Seleziona un orario disponibile.");
      return;
    }
    if (!form.checkValidity()) {
      form.reportValidity();
      EasyDoctor.setStatus(bookingMessage, "error", "Controlla i campi obbligatori.");
      return;
    }
    const payload = { slotId: selectedSlot.id,
      patientName: document.getElementById("patient-name").value.trim(),
      patientEmail: document.getElementById("patient-email").value.trim(),
      patientPhone: document.getElementById("patient-phone").value.trim(),
      notes: document.getElementById("notes").value.trim() };
    submitButton.disabled = true;
    submitButton.textContent = "Invio in corso…";
    try {
      const appointment = await EasyDoctor.authRequest("/api/public/appointments", { method: "POST", body: JSON.stringify(payload) });
      const center = appointment.slot.doctor.medicalCenter;
      document.getElementById("booking-code").textContent = appointment.bookingCode;
      document.getElementById("booking-summary").textContent = EasyDoctor.doctorName(appointment) + " · "
        + EasyDoctor.formatSlotDate(appointment) + (center ? " · " + center.name + ", " + center.address : "")
        + " · " + EasyDoctor.formatCurrency(appointment.cost);
      document.getElementById("manage-booking-link").href = "prenotazione.html?bookingCode=" + encodeURIComponent(appointment.bookingCode);
      visitSection.hidden = true;
      form.hidden = true;
      successPanel.hidden = false;
      successPanel.focus();
    } catch (error) {
      EasyDoctor.setStatus(bookingMessage, "error", error.status === 409
        ? "L’orario non è più disponibile. Scegline un altro."
        : EasyDoctor.errorMessage(error, "Prenotazione non riuscita."));
      if (error.status === 409) await loadSlots();
      submitButton.disabled = !selectedSlot;
    } finally {
      submitButton.textContent = "Conferma la prenotazione";
    }
  });

  async function initialize() {
    const account = await EasyDoctor.whenAuthReady();
    if (!account || account.role !== "USER") {
      visitSection.hidden = true;
      form.hidden = true;
      authRequired.hidden = false;
      if (!account) {
        const next = new URLSearchParams({ next: "prenota" });
        for (const key of ["specialization", "doctorId"]) {
          if (query.has(key)) next.set(key, query.get(key));
        }
        authRequired.querySelector("a").href = "admin.html?" + next;
      }
      if (account) {
        document.getElementById("booking-auth-title").textContent = "Prenotazione riservata ai pazienti";
        document.getElementById("booking-auth-message").textContent =
          "L’account " + account.role + " mantiene le proprie funzioni nell’area personale.";
        authRequired.querySelector("a").textContent = "Apri area personale";
      }
      return;
    }
    prefillUser(account);
    await initializeCatalog();
  }

  window.addEventListener("easydoctor:authchange", function (event) {
    if (!event.detail) {
      visitSection.hidden = true;
      form.hidden = true;
      authRequired.hidden = false;
    }
  });
  initialize();
}());
