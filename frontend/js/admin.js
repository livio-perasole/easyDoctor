(function () {
  "use strict";
  const loginSection = document.getElementById("login-section");
  const loginForm = document.getElementById("login-form");
  const loginMessage = document.getElementById("login-message");
  document.getElementById("register-link").href = "registrazione.html" + location.search + location.hash;
  const dashboard = document.getElementById("dashboard");
  const dashboardMessage = document.getElementById("dashboard-message");
  let me = null;
  let adminDoctors = [];
  let medicalCenters = [];
  let availabilitySlots = [];
  let selectedAvailabilityDate = EasyDoctor.localToday();
  let availabilityMonth = new Date(new Date().getFullYear(), new Date().getMonth(), 1);
  const availabilityTimeSelect = document.getElementById("availability-time");
  const availabilityCalendarGrid = document.getElementById("availability-calendar-grid");
  const availabilityTimeChoices = [
    { start: "09:00", end: "10:00" },
    { start: "11:00", end: "12:00" },
    { start: "15:00", end: "16:00" }
  ];
  const availabilityMonthFormatter = new Intl.DateTimeFormat("it-IT", { month: "long", year: "numeric" });
  const availabilityDateFormatter = new Intl.DateTimeFormat("it-IT", { weekday: "long", day: "numeric", month: "long", year: "numeric" });

  function statusBadge(status) {
    return EasyDoctor.createElement("span", "badge " + EasyDoctor.statusClass(status), EasyDoctor.statusLabel(status));
  }

  function isCancelled(appointment) {
    return EasyDoctor.normalizedStatus(appointment.status) === "CANCELLED";
  }

  function dateValue(date) {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, "0");
    const day = String(date.getDate()).padStart(2, "0");
    return year + "-" + month + "-" + day;
  }

  function localDateTime(value, time) {
    const dateParts = value.split("-").map(Number);
    const timeParts = time.split(":").map(Number);
    return new Date(dateParts[0], dateParts[1] - 1, dateParts[2], timeParts[0], timeParts[1]);
  }

  function availabilityOverlaps(value, choice) {
    const start = localDateTime(value, choice.start);
    const end = localDateTime(value, choice.end);
    return availabilitySlots.some(function (slot) {
      return new Date(slot.startAt) < end && new Date(slot.endAt) > start;
    });
  }

  function renderAvailabilityTimes() {
    const selectedDate = selectedAvailabilityDate;
    availabilityTimeSelect.replaceChildren();
    const placeholder = EasyDoctor.createElement("option", "", "Seleziona una fascia oraria");
    placeholder.value = "";
    availabilityTimeSelect.append(placeholder);
    let availableCount = 0;
    availabilityTimeChoices.forEach(function (choice) {
      const start = localDateTime(selectedDate, choice.start);
      if (start.getDay() === 0 || start.getDay() === 6 || start <= new Date() || availabilityOverlaps(selectedDate, choice)) return;
      const option = EasyDoctor.createElement("option", "", choice.start + " – " + choice.end);
      option.value = choice.start + "|" + choice.end;
      availableCount++;
      availabilityTimeSelect.append(option);
    });
    availabilityTimeSelect.disabled = availableCount === 0;
    document.querySelector(".slot-creator").hidden = availableCount === 0;
    document.getElementById("availability-selected-date").textContent =
      "Fasce di " + availabilityDateFormatter.format(localDateTime(selectedDate, "12:00"));
  }

  function renderAvailabilityCalendar() {
    const daysWithSlots = new Set(availabilitySlots.map(slot => slot.startAt.slice(0, 10)));
    const firstDay = new Date(availabilityMonth.getFullYear(), availabilityMonth.getMonth(), 1);
    const daysInMonth = new Date(availabilityMonth.getFullYear(), availabilityMonth.getMonth() + 1, 0).getDate();
    const leadingDays = (firstDay.getDay() + 6) % 7;
    document.getElementById("availability-calendar-title").textContent = availabilityMonthFormatter.format(firstDay);
    availabilityCalendarGrid.replaceChildren();

    for (let index = 0; index < leadingDays; index++) {
      availabilityCalendarGrid.append(EasyDoctor.createElement("span", "availability-day-placeholder"));
    }
    for (let day = 1; day <= daysInMonth; day++) {
      const date = new Date(availabilityMonth.getFullYear(), availabilityMonth.getMonth(), day);
      const value = dateValue(date);
      const button = EasyDoctor.createElement("button", "availability-day", String(day));
      button.type = "button";
      const hasSlots = daysWithSlots.has(value);
      button.classList.toggle("has-slots", hasSlots);
      button.setAttribute("aria-label", availabilityDateFormatter.format(date) + (hasSlots ? ", con fasce in calendario" : ""));
      button.setAttribute("aria-pressed", String(value === selectedAvailabilityDate));
      if (value === EasyDoctor.localToday()) {
        button.classList.add("is-today");
        button.setAttribute("aria-current", "date");
      }
      if (value === selectedAvailabilityDate) button.classList.add("is-selected");
      button.addEventListener("click", function () {
        selectAgendaDate(value);
        availabilityCalendarGrid.querySelector('[aria-pressed="true"]').focus({ preventScroll: true });
      });
      availabilityCalendarGrid.append(button);
    }
  }

  function changeAvailabilityMonth(offset) {
    const next = new Date(availabilityMonth.getFullYear(), availabilityMonth.getMonth() + offset, 1);
    selectAgendaDate(dateValue(next));
  }

  function selectAgendaDate(value) {
    selectedAvailabilityDate = value || EasyDoctor.localToday();
    availabilityMonth = localDateTime(selectedAvailabilityDate, "12:00");
    document.getElementById("doctor-date-filter").value = selectedAvailabilityDate;
    document.querySelector(".slot-creator").open = false;
    EasyDoctor.setStatus(document.getElementById("availability-message"), "", "");
    renderAvailability();
    loadDoctorAppointments().catch(error => EasyDoctor.setStatus(dashboardMessage, "error", EasyDoctor.errorMessage(error)));
  }

  function cell(main, sub) {
    const wrapper = EasyDoctor.createElement("div", "table-text");
    wrapper.append(EasyDoctor.createElement("strong", "", main || "—"));
    if (sub) wrapper.append(EasyDoctor.createElement("small", "", sub));
    return wrapper;
  }

  function action(label, variant, handler) {
    const button = EasyDoctor.createElement("button", "button button-small " + variant, label);
    button.type = "button";
    button.addEventListener("click", handler);
    return button;
  }

  async function api(path, options) {
    try {
      return await EasyDoctor.authRequest(path, options);
    } catch (error) {
      if (error.status === 401) showLogin("La sessione non è più valida. Accedi di nuovo.");
      throw error;
    }
  }

  function showLogin(message) {
    const fromDashboard = !dashboard.hidden;
    me = null;
    dashboard.hidden = true;
    loginSection.hidden = false;
    loginForm.reset();
    EasyDoctor.setStatus(loginMessage, message ? "error" : "", message || "");
    if (fromDashboard) window.scrollTo({ top: 0, behavior: "instant" });
  }

  function showDashboard(account) {
    me = account;
    loginSection.hidden = true;
    dashboard.hidden = false;
    const roleLabels = { ADMIN: "Amministrazione", DOCTOR: "Area medico", USER: "Area paziente" };
    document.getElementById("dashboard-role").textContent = roleLabels[account.role];
    document.getElementById("dashboard-title").textContent = account.displayName || account.username;
    if (account.role === "DOCTOR") {
      selectedAvailabilityDate = EasyDoctor.localToday();
      availabilityMonth = new Date();
      availabilitySlots = [];
      document.getElementById("doctor-date-filter").value = selectedAvailabilityDate;
      document.querySelector(".slot-creator").open = false;
      EasyDoctor.setStatus(document.getElementById("availability-message"), "", "");
      renderAvailability();
    }
    ["ADMIN", "DOCTOR", "USER"].forEach(function (role) {
      document.getElementById(role.toLowerCase() + "-panel").hidden = role !== account.role;
    });
  }

  async function loadSpecializations(select) {
    const values = EasyDoctor.asList(await EasyDoctor.request("/api/public/specializations"));
    select.replaceChildren();
    values.forEach(function (item) {
      const option = EasyDoctor.createElement("option", "", item.label);
      option.value = item.code;
      select.append(option);
    });
  }

  async function loadMedicalCenters() {
    medicalCenters = EasyDoctor.asList(await EasyDoctor.request("/api/public/medical-centers"));
    populateCenterOptions();
  }

  function populateCenterOptions(selectedId) {
    const select = document.getElementById("doctor-center");
    const specialization = document.getElementById("doctor-specialization").value;
    const compatible = medicalCenters.filter(function (center) {
      return !specialization || EasyDoctor.asList(center.specializations).some(function (item) {
        return item.code === specialization;
      });
    });
    select.replaceChildren();
    compatible.forEach(function (center) {
      const item = EasyDoctor.createElement("option", "", center.name + " · " + center.address);
      item.value = center.id;
      select.append(item);
    });
    if (selectedId) select.value = selectedId;
    select.disabled = !compatible.length;
  }

  async function loadAdminSummary() {
    const summary = await api("/api/admin/summary");
    ["total", "requested", "confirmed", "cancelled"].forEach(function (key) {
      document.getElementById("summary-" + key).textContent = summary[key] || 0;
    });
    document.getElementById("summary-available").textContent = summary.availableFutureSlots || 0;
  }

  async function loadFinancialSummary() {
    const role = me.role.toLowerCase();
    const summary = await api("/api/" + role + "/financial-summary");
    const patientView = me.role === "USER";
    document.getElementById("financial-title").textContent = patientView ? "I costi delle mie visite" : "Dashboard finanziaria";
    document.getElementById("financial-caption").textContent = patientView
      ? "Costi sostenuti e programmati per le tue prenotazioni."
      : me.role === "DOCTOR" ? "Ricavi relativi esclusivamente alle tue visite." : "Ricavi complessivi di tutti i medici e centri.";
    document.getElementById("financial-total-label").textContent = patientView ? "Costi complessivi" : "Ricavi complessivi";
    document.getElementById("financial-completed-label").textContent = patientView ? "Costi sostenuti" : "Ricavi maturati";
    document.getElementById("financial-scheduled-label").textContent = patientView ? "Costi programmati" : "Ricavi programmati";
    ["total", "completed", "scheduled"].forEach(function (key) {
      document.getElementById("financial-" + key).textContent = EasyDoctor.formatCurrency(summary[key]);
    });
    const completedCount = summary.completedAppointments || 0;
    const scheduledCount = summary.scheduledAppointments || 0;
    document.getElementById("financial-completed-count").textContent = completedCount + (completedCount === 1 ? " visita completata" : " visite completate");
    document.getElementById("financial-scheduled-count").textContent = scheduledCount + (scheduledCount === 1 ? " visita programmata" : " visite programmate");
  }

  function resetDoctorForm() {
    const form = document.getElementById("doctor-form");
    form.reset();
    document.getElementById("doctor-id").value = "";
    document.getElementById("doctor-username").disabled = false;
    document.getElementById("doctor-password").disabled = false;
    document.getElementById("doctor-submit").textContent = "Aggiungi medico";
    document.getElementById("doctor-edit-cancel").hidden = true;
    populateCenterOptions();
  }

  function editDoctor(doctor) {
    document.getElementById("doctor-id").value = doctor.id;
    document.getElementById("doctor-name").value = doctor.name;
    document.getElementById("doctor-username").value = doctor.username;
    document.getElementById("doctor-username").disabled = true;
    document.getElementById("doctor-password").value = "";
    document.getElementById("doctor-password").disabled = true;
    document.getElementById("doctor-specialization").value = doctor.specialization;
    populateCenterOptions(doctor.medicalCenter && doctor.medicalCenter.id);
    document.getElementById("doctor-bio").value = doctor.bio;
    document.getElementById("doctor-fee").value = Number(doctor.consultationFee).toFixed(2);
    document.getElementById("doctor-submit").textContent = "Salva modifiche";
    document.getElementById("doctor-edit-cancel").hidden = false;
    document.getElementById("doctor-form").scrollIntoView({ behavior: "smooth", block: "center" });
  }

  async function toggleDoctor(doctor) {
    await api("/api/admin/doctors/" + doctor.id + "/active", {
      method: "PATCH", body: JSON.stringify({ active: !doctor.active })
    });
    EasyDoctor.setStatus(dashboardMessage, "success", doctor.active ? "Medico disattivato." : "Medico riattivato.");
    await Promise.all([loadAdminDoctors(), loadAdminSummary()]);
  }

  async function loadAdminDoctors() {
    adminDoctors = EasyDoctor.asList(await api("/api/admin/doctors"));
    const body = document.getElementById("admin-doctors-body");
    const filter = document.getElementById("admin-doctor-filter");
    body.replaceChildren();
    filter.replaceChildren(EasyDoctor.createElement("option", "", "Tutti"));
    filter.firstChild.value = "";
    adminDoctors.forEach(function (doctor) {
      const row = EasyDoctor.createElement("tr");
      const status = EasyDoctor.createElement("td");
      status.append(EasyDoctor.createElement("span", "badge " + (doctor.active ? "badge-confirmed" : "badge-cancelled"), doctor.active ? "Attivo" : "Disattivato"));
      const actions = EasyDoctor.createElement("td");
      const group = EasyDoctor.createElement("div", "table-actions");
      group.append(action("Modifica", "button-outline", function () { editDoctor(doctor); }));
      group.append(action(doctor.active ? "Disattiva" : "Riattiva", doctor.active ? "button-danger" : "button-secondary", function () { toggleDoctor(doctor); }));
      actions.append(group);
      const name = EasyDoctor.createElement("td"); name.append(cell(doctor.name, doctor.bio));
      const specialty = EasyDoctor.createElement("td"); specialty.textContent = doctor.specialty;
      const fee = EasyDoctor.createElement("td", "currency-cell", EasyDoctor.formatCurrency(doctor.consultationFee));
      const account = EasyDoctor.createElement("td"); account.textContent = doctor.username;
      const center = EasyDoctor.createElement("td"); center.append(cell(
        doctor.medicalCenter && doctor.medicalCenter.name,
        doctor.medicalCenter && doctor.medicalCenter.address));
      row.append(name, specialty, center, fee, account, status, actions);
      body.append(row);
      const option = EasyDoctor.createElement("option", "", doctor.name); option.value = doctor.id; filter.append(option);
    });
    EasyDoctor.setStatus(document.getElementById("doctors-status"), adminDoctors.length ? "" : "info", adminDoctors.length ? "" : "Nessun medico presente.");
  }

  function simpleAppointmentRow(appointment) {
    const row = EasyDoctor.createElement("tr");
    const booking = EasyDoctor.createElement("td"); booking.append(cell(appointment.bookingCode, appointment.createdAt ? "Creata " + EasyDoctor.formatDateTime(appointment.createdAt) : ""));
    const visit = EasyDoctor.createElement("td"); visit.append(cell(EasyDoctor.doctorName(appointment), EasyDoctor.doctorSpecialty(appointment) + " · " + EasyDoctor.medicalCenterLabel(appointment) + " · " + EasyDoctor.formatSlotDate(appointment)));
    const patient = EasyDoctor.createElement("td"); patient.append(cell(appointment.patientName, appointment.patientEmail + " · " + appointment.patientPhone));
    const cost = EasyDoctor.createElement("td", isCancelled(appointment) ? "" : "currency-cell",
      isCancelled(appointment) ? "—" : EasyDoctor.formatCurrency(appointment.cost));
    const state = EasyDoctor.createElement("td"); state.append(statusBadge(appointment.status));
    row.append(booking, visit, patient, cost, state);
    return row;
  }

  async function loadAdminAppointments() {
    const params = new URLSearchParams();
    const status = document.getElementById("admin-status-filter").value;
    const doctorId = document.getElementById("admin-doctor-filter").value;
    const date = document.getElementById("admin-date-filter").value;
    if (status) params.set("status", status); if (doctorId) params.set("doctorId", doctorId); if (date) params.set("date", date);
    const appointments = EasyDoctor.asList(await api("/api/admin/appointments" + (params.size ? "?" + params : "")));
    const body = document.getElementById("admin-appointments-body"); body.replaceChildren();
    appointments.forEach(function (item) { body.append(simpleAppointmentRow(item)); });
    document.getElementById("admin-appointments-count").textContent = appointments.length + " risultati";
    EasyDoctor.setStatus(document.getElementById("admin-appointments-status"), appointments.length ? "" : "info", appointments.length ? "" : "Nessun appuntamento per i filtri scelti.");
  }

  async function loadAvailability() {
    availabilitySlots = EasyDoctor.asList(await api("/api/doctor/availability"));
    renderAvailability();
  }

  function renderAvailability() {
    const slots = availabilitySlots.filter(slot => slot.startAt.slice(0, 10) === selectedAvailabilityDate);
    const body = document.getElementById("availability-body");
    body.replaceChildren();
    slots.forEach(function (slot) {
      const row = EasyDoctor.createElement("li", "daily-slot");
      const hours = EasyDoctor.formatTime(slot.startAt) + " – " + EasyDoctor.formatTime(slot.endAt);
      row.append(EasyDoctor.createElement("strong", "", hours),
        EasyDoctor.createElement("span", "slot-state", slot.booked ? "Prenotata" : "Libera"));
      if (!slot.booked) {
        const remove = action("Rimuovi", "slot-remove", async function () {
          remove.disabled = true;
          try {
            await api("/api/doctor/availability/" + slot.id, { method: "DELETE" });
            await loadAvailability();
          } catch (error) {
            EasyDoctor.setStatus(document.getElementById("availability-message"), "error", EasyDoctor.errorMessage(error));
            remove.disabled = false;
          }
        });
        remove.setAttribute("aria-label", "Rimuovi la fascia " + hours);
        row.append(remove);
      }
      body.append(row);
    });
    if (!slots.length) body.append(EasyDoctor.createElement("li", "hours-empty", "Nessuna fascia futura per questo giorno."));
    renderAvailabilityCalendar();
    renderAvailabilityTimes();
  }

  function emptyRow(columns, message) {
    const row = EasyDoctor.createElement("tr"); const cellElement = EasyDoctor.createElement("td", "empty-cell", message); cellElement.colSpan = columns; row.append(cellElement); return row;
  }

  async function updateDoctorAppointment(appointment, status) {
    let reason = null;
    if (status === "CANCELLED") {
      reason = window.prompt("Motivazione della cancellazione (obbligatoria):");
      if (reason === null) return;
    }
    try {
      await api("/api/doctor/appointments/" + appointment.id + "/status", { method: "PATCH", body: JSON.stringify({ status: status, reason: reason }) });
      EasyDoctor.setStatus(dashboardMessage, "success", "Appuntamento aggiornato.");
      await Promise.all([loadDoctorAppointments(), loadFinancialSummary(), loadAvailability()]);
    } catch (error) {
      EasyDoctor.setStatus(dashboardMessage, "error", EasyDoctor.errorMessage(error));
    }
  }

  function reportButtons(reports, allowDelete) {
    const list = EasyDoctor.createElement("div", "report-list");
    EasyDoctor.asList(reports).forEach(function (report) {
      const item = EasyDoctor.createElement("div", "report-item");
      const download = action(report.filename, "button-ghost", async function () {
        try { await EasyDoctor.downloadReport(report); }
        catch (error) { EasyDoctor.setStatus(dashboardMessage, "error", EasyDoctor.errorMessage(error)); }
      });
      download.title = "Scarica " + report.filename;
      item.append(download);
      if (allowDelete) {
        item.append(action("Rimuovi", "button-danger", async function () {
          if (!window.confirm("Vuoi rimuovere questo file dal referto?")) return;
          try {
            await api("/api/doctor/reports/" + report.id, { method: "DELETE" });
            await loadDoctorAppointments();
          } catch (error) {
            EasyDoctor.setStatus(dashboardMessage, "error", EasyDoctor.errorMessage(error));
          }
        }));
      }
      list.append(item);
    });
    return list;
  }

  function reportUpload(appointment) {
    const wrapper = EasyDoctor.createElement("div", "report-upload");
    const input = EasyDoctor.createElement("input", "report-file-input");
    input.type = "file";
    input.multiple = true;
    input.accept = ".pdf,.png,.jpg,.jpeg,.webp,application/pdf,image/png,image/jpeg,image/webp";
    input.setAttribute("aria-label", "File del referto per " + appointment.patientName);
    const upload = action("Carica referto", "button-primary", async function () {
      if (!input.files.length) {
        EasyDoctor.setStatus(dashboardMessage, "error", "Seleziona almeno un file del referto.");
        return;
      }
      const data = new FormData();
      Array.from(input.files).forEach(function (file) { data.append("files", file); });
      upload.disabled = true;
      try {
        await api("/api/doctor/appointments/" + appointment.id + "/reports", { method: "POST", body: data });
        EasyDoctor.setStatus(dashboardMessage, "success", "Referto caricato correttamente.");
        await loadDoctorAppointments();
      } catch (error) {
        EasyDoctor.setStatus(dashboardMessage, "error", EasyDoctor.errorMessage(error));
      } finally { upload.disabled = false; }
    });
    upload.disabled = true;
    const chooser = EasyDoctor.createElement("label", "file-chooser");
    const caption = EasyDoctor.createElement("span", "", "Scegli PDF o immagini");
    chooser.append(caption, input);
    input.addEventListener("change", function () {
      upload.disabled = !input.files.length;
      caption.textContent = Array.from(input.files).map(file => file.name).join(" · ") || "Scegli PDF o immagini";
    });
    wrapper.append(chooser, upload);
    return wrapper;
  }

  function doctorAppointmentRow(appointment) {
    const row = EasyDoctor.createElement("article", "agenda-visit");
    const time = EasyDoctor.createElement("time", "", EasyDoctor.formatTime(EasyDoctor.slotStart(appointment)));
    const main = EasyDoctor.createElement("div", "agenda-patient");
    main.append(EasyDoctor.createElement("strong", "", appointment.patientName), statusBadge(appointment.status));
    const details = EasyDoctor.createElement("details", "agenda-details");
    details.append(EasyDoctor.createElement("summary", "", "Dettagli della visita"));
    const data = [
      EasyDoctor.formatSlotDate(appointment), EasyDoctor.medicalCenterLabel(appointment),
      appointment.bookingCode, appointment.patientEmail, appointment.patientPhone, appointment.notes
    ];
    if (!isCancelled(appointment)) data.push(EasyDoctor.formatCurrency(appointment.cost));
    data.filter(Boolean).forEach(value => details.append(EasyDoctor.createElement("p", "", value)));
    main.append(details);
    const actionsCell = EasyDoctor.createElement("div");
    const actions = EasyDoctor.createElement("div", "table-actions");
    if (appointment.status === "REQUESTED") actions.append(action("Conferma", "button-primary", function () { updateDoctorAppointment(appointment, "CONFIRMED"); }));
    if (appointment.status === "CONFIRMED") actions.append(action("Completa", "button-secondary", function () { updateDoctorAppointment(appointment, "COMPLETED"); }));
    if (["REQUESTED", "CONFIRMED"].includes(appointment.status)) actions.append(action("Rifiuta", "button-danger", function () { updateDoctorAppointment(appointment, "CANCELLED"); }));
    if (actions.children.length) actionsCell.append(actions);
    if (appointment.status === "COMPLETED") {
      const jump = EasyDoctor.createElement("a", "text-link", "Gestisci referti");
      jump.href = "#referti-visita-" + appointment.id;
      actionsCell.append(jump);
    }
    row.append(time, main, actionsCell);
    return row;
  }

  let agendaRequest = 0;
  async function loadDoctorAppointments() {
    const requestId = ++agendaRequest;
    const params = new URLSearchParams();
    const date = document.getElementById("doctor-date-filter").value; const status = document.getElementById("doctor-status-filter").value;
    if (date) params.set("date", date); if (status) params.set("status", status);
    const [filtered, completed] = await Promise.all([
      api("/api/doctor/appointments" + (params.size ? "?" + params : "")),
      api("/api/doctor/appointments?status=COMPLETED")
    ]);
    if (requestId !== agendaRequest) return;
    const items = EasyDoctor.asList(filtered);
    const archive = document.getElementById("completed-visits");
    archive.replaceChildren();
    EasyDoctor.asList(completed).forEach(function (appointment) {
      const row = EasyDoctor.createElement("article", "completed-visit");
      row.id = "referti-visita-" + appointment.id;
      const title = EasyDoctor.createElement("div");
      title.append(EasyDoctor.createElement("strong", "", appointment.patientName),
        EasyDoctor.createElement("p", "", EasyDoctor.formatSlotDate(appointment)));
      const reports = EasyDoctor.asList(appointment.reports);
      if (reports.length) title.append(EasyDoctor.createElement("span", "report-ready", "✓ Referti caricati: " + reports.length));
      const editor = EasyDoctor.createElement("details", "report-editor");
      editor.append(EasyDoctor.createElement("summary", "", "Gestisci referti (" + reports.length + ")"), reportUpload(appointment));
      if (reports.length) editor.append(reportButtons(reports, true));
      row.append(title, editor);
      archive.append(row);
    });
    if (!archive.childElementCount) archive.append(EasyDoctor.createElement("p", "empty-state", "Nessuna visita conclusa."));
    const body = document.getElementById("doctor-appointments-body"); body.replaceChildren();
    items.forEach(function (item) { body.append(doctorAppointmentRow(item)); });
    document.getElementById("doctor-appointments-count").textContent = items.length ? items.length + (items.length === 1 ? " appuntamento" : " appuntamenti") : "";
    EasyDoctor.setStatus(document.getElementById("doctor-appointments-status"), items.length ? "" : "info",
      items.length ? "" : "Nessun appuntamento per i filtri scelti.");
  }

  function userAppointmentCard(appointment) {
    const card = EasyDoctor.createElement("article", "appointment-card compact-card");
    const head = EasyDoctor.createElement("div", "appointment-head");
    const title = EasyDoctor.createElement("div"); title.append(EasyDoctor.createElement("h3", "", EasyDoctor.doctorSpecialty(appointment)), EasyDoctor.createElement("p", "", EasyDoctor.doctorName(appointment)));
    head.append(title, statusBadge(appointment.status));
    const details = EasyDoctor.createElement("p", "appointment-meta", EasyDoctor.formatSlotDate(appointment) + " · "
      + EasyDoctor.medicalCenterLabel(appointment) + " · " + appointment.bookingCode);
    card.append(head, details);
    if (!isCancelled(appointment)) {
      card.append(EasyDoctor.createElement("p", "appointment-cost", "Costo visita: " + EasyDoctor.formatCurrency(appointment.cost)));
    }
    if (appointment.cancellationReason) card.append(EasyDoctor.createElement("p", "cancellation-reason", "Motivazione: " + appointment.cancellationReason));
    if (["REQUESTED", "CONFIRMED"].includes(appointment.status) && new Date(appointment.slot.startAt) > new Date()) {
      card.append(action("Annulla prenotazione", "button-danger", async function () {
        if (!window.confirm("Vuoi annullare questa prenotazione?")) return;
        await api("/api/user/appointments/" + appointment.id + "/cancel", { method: "PATCH" });
        await Promise.all([loadUserAppointments(), loadFinancialSummary()]);
      }));
    }
    return card;
  }

  function userReportCard(appointment) {
    const card = EasyDoctor.createElement("article", "appointment-card compact-card report-card");
    const head = EasyDoctor.createElement("div", "appointment-head");
    const title = EasyDoctor.createElement("div");
    title.append(EasyDoctor.createElement("p", "doctor-specialty", EasyDoctor.doctorSpecialty(appointment)),
      EasyDoctor.createElement("h3", "", EasyDoctor.doctorName(appointment)));
    const reports = EasyDoctor.asList(appointment.reports);
    head.append(title, EasyDoctor.createElement("span", "badge " + (reports.length ? "badge-completed" : "badge-requested"),
      reports.length ? "Disponibile" : "In attesa"));
    card.append(head,
      EasyDoctor.createElement("p", "appointment-meta", EasyDoctor.formatSlotDate(appointment)),
      EasyDoctor.createElement("p", "appointment-meta", EasyDoctor.medicalCenterLabel(appointment)));
    if (appointment.notes) card.append(EasyDoctor.createElement("p", "report-description", appointment.notes));
    if (reports.length) card.append(reportButtons(reports, false));
    else card.append(EasyDoctor.createElement("p", "report-unavailable", "Referto non ancora disponibile"));
    return card;
  }

  async function loadUserAppointments() {
    const items = EasyDoctor.asList(await api("/api/user/appointments"));
    const active = document.getElementById("user-active"); const history = document.getElementById("user-history");
    const reports = document.getElementById("user-reports");
    active.replaceChildren(); history.replaceChildren(); reports.replaceChildren();
    const now = new Date();
    const isUpcoming = item => ["REQUESTED", "CONFIRMED"].includes(item.status) && new Date(item.slot.startAt) >= now;
    const upcoming = items.filter(isUpcoming).sort((a,b) => new Date(a.slot.startAt) - new Date(b.slot.startAt));
    upcoming.forEach(function (item, index) {
      const card = userAppointmentCard(item);
      if (!index) {
        const date = new Date(item.slot.startAt);
        const stamp = EasyDoctor.createElement("div", "next-date");
        stamp.append(EasyDoctor.createElement("strong", "", date.getDate().toString()),
          EasyDoctor.createElement("span", "", date.toLocaleString("it-IT", {month:"long"})));
        card.classList.add("next-appointment");
        card.prepend(stamp);
      }
      active.append(card);
    });
    items.sort((a,b) => new Date(b.slot.startAt) - new Date(a.slot.startAt)).forEach(function (item) {
      const isActive = isUpcoming(item);
      if (!isActive) history.append(userAppointmentCard(item));
      const isPastVisit = item.status === "COMPLETED"
        || (item.status !== "CANCELLED" && new Date(item.slot.startAt) < new Date());
      if (isPastVisit) reports.append(userReportCard(item));
    });
    if (!active.children.length) active.append(EasyDoctor.createElement("p", "empty-state", "Non hai prenotazioni attive."));
    if (!reports.children.length) reports.append(EasyDoctor.createElement("p", "empty-state", "Non ci sono ancora visite effettuate con referti associabili."));
    if (!history.children.length) history.append(EasyDoctor.createElement("p", "empty-state", "Lo storico è ancora vuoto."));
  }

  async function loadRoleData() {
    EasyDoctor.setStatus(dashboardMessage, "loading", "Aggiornamento dati…");
    try {
      if (me.role === "ADMIN") await Promise.all([loadFinancialSummary(), loadAdminSummary(), loadAdminDoctors().then(loadAdminAppointments)]);
      if (me.role === "DOCTOR") await Promise.all([loadFinancialSummary(), loadAvailability(), loadDoctorAppointments()]);
      if (me.role === "USER") await Promise.all([loadFinancialSummary(), loadUserAppointments()]);
      EasyDoctor.setStatus(dashboardMessage, "", "");
    } catch (error) {
      if (error.status !== 401) EasyDoctor.setStatus(dashboardMessage, "error", EasyDoctor.errorMessage(error));
    }
  }

  loginForm.addEventListener("submit", async function (event) {
    event.preventDefault();
    if (!loginForm.checkValidity()) { loginForm.reportValidity(); return; }
    const button = document.getElementById("login-submit"); button.disabled = true;
    try {
      const account = await EasyDoctor.login(document.getElementById("username").value.trim(),
        document.getElementById("password").value);
      if (!location.hash) window.scrollTo({ top: 0, behavior: "instant" });
      await enterAccount(account);
    } catch (error) {
      EasyDoctor.setStatus(loginMessage, "error", error.status === 401 ? "Credenziali non valide." : EasyDoctor.errorMessage(error));
    } finally { button.disabled = false; }
  });

  document.getElementById("logout-button").addEventListener("click", async function () {
    try { await EasyDoctor.logout(); } finally { showLogin(""); }
  });
  document.getElementById("refresh-button").addEventListener("click", loadRoleData);
  document.getElementById("doctor-edit-cancel").addEventListener("click", resetDoctorForm);
  document.getElementById("doctor-specialization").addEventListener("change", function () { populateCenterOptions(); });
  ["admin-status-filter", "admin-doctor-filter", "admin-date-filter"].forEach(function (id) { document.getElementById(id).addEventListener("change", loadAdminAppointments); });
  document.getElementById("doctor-date-filter").addEventListener("change", event => selectAgendaDate(event.target.value));
  document.getElementById("doctor-status-filter").addEventListener("change", loadDoctorAppointments);
  document.getElementById("availability-month-previous").addEventListener("click", function () { changeAvailabilityMonth(-1); });
  document.getElementById("availability-month-next").addEventListener("click", function () { changeAvailabilityMonth(1); });

  document.getElementById("doctor-form").addEventListener("submit", async function (event) {
    event.preventDefault(); const form = event.currentTarget;
    if (!form.checkValidity()) { form.reportValidity(); return; }
    const id = document.getElementById("doctor-id").value;
    const payload = { name: document.getElementById("doctor-name").value.trim(),
      specialization: document.getElementById("doctor-specialization").value,
      medicalCenterId: Number(document.getElementById("doctor-center").value),
      consultationFee: Number(document.getElementById("doctor-fee").value),
      bio: document.getElementById("doctor-bio").value.trim() };
    if (!id) { payload.username = document.getElementById("doctor-username").value.trim(); payload.password = document.getElementById("doctor-password").value; }
    try {
      await api("/api/admin/doctors" + (id ? "/" + id : ""), { method: id ? "PATCH" : "POST", body: JSON.stringify(payload) });
      resetDoctorForm(); EasyDoctor.setStatus(document.getElementById("doctor-form-message"), "success", id ? "Medico aggiornato." : "Medico creato con ruolo DOCTOR.");
      await loadAdminDoctors();
    } catch (error) { EasyDoctor.setStatus(document.getElementById("doctor-form-message"), "error", EasyDoctor.errorMessage(error)); }
  });

  document.getElementById("availability-form").addEventListener("submit", async function (event) {
    event.preventDefault();
    const message = document.getElementById("availability-message");
    if (!availabilityTimeSelect.value) {
      EasyDoctor.setStatus(message, "error", "Scegli una fascia oraria.");
      availabilityTimeSelect.focus();
      return;
    }
    const times = availabilityTimeSelect.value.split("|");
    const payload = { date: selectedAvailabilityDate, startTime: times[0], endTime: times[1] };
    try {
      await api("/api/doctor/availability", { method: "POST", body: JSON.stringify(payload) });
      availabilityTimeSelect.value = "";
      EasyDoctor.setStatus(message, "success", "Disponibilità aggiunta.");
      await loadAvailability();
    } catch (error) { EasyDoctor.setStatus(message, "error", EasyDoctor.errorMessage(error)); }
  });

  async function enterAccount(account) {
      const params = new URLSearchParams(location.search);
      if (account.role === "USER" && params.get("next") === "prenota") {
        params.delete("next");
        location.replace("prenota.html" + (params.size ? "?" + params : ""));
        return;
      }
      showDashboard(account);
      if (account.role === "ADMIN") {
        await Promise.all([loadSpecializations(document.getElementById("doctor-specialization")), loadMedicalCenters()]);
        populateCenterOptions();
      }
      await loadRoleData();
      if (account.role === "USER" && location.hash === "#referti") document.getElementById("reports-title").focus();
      if (account.role === "DOCTOR" && location.hash === "#availability-title") document.getElementById("availability-title").focus();
      if (account.role === "ADMIN" && location.hash === "#admin-appointments-title") document.getElementById("admin-appointments-title").focus();
  }

  document.querySelectorAll("[data-day-step]").forEach(function (button) {
    button.addEventListener("click", function () {
      const field = document.getElementById("doctor-date-filter");
      if (!field.value) field.value = EasyDoctor.localToday();
      field.stepUp(Number(button.dataset.dayStep));
      selectAgendaDate(field.value);
    });
  });
  async function restore() {
    const account = await EasyDoctor.whenAuthReady();
    if (!account) return;
    try {
      await enterAccount(account);
    }
    catch (error) { showLogin(error.status === 401 ? "Accedi per continuare." : EasyDoctor.errorMessage(error)); }
  }
  window.addEventListener("easydoctor:authchange", function (event) {
    if (!event.detail && !dashboard.hidden) showLogin("");
  });
  restore();
}());
