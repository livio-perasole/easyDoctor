(function () {
  const form = document.getElementById("lookup-form");
  const codeInput = document.getElementById("booking-code-input");
  const emailInput = document.getElementById("lookup-email");
  const submitButton = document.getElementById("lookup-submit");
  const lookupMessage = document.getElementById("lookup-message");
  const result = document.getElementById("appointment-result");
  const cancelButton = document.getElementById("cancel-booking");
  const cancelMessage = document.getElementById("cancel-message");
  let lookupCredentials = null;
  let currentAppointment = null;
  const accountSection = document.getElementById("account-appointments-section");
  const accountList = document.getElementById("account-appointments-list");
  const accountStatus = document.getElementById("account-appointments-status");
  let accountEmail = "";

  const queryCode = new URLSearchParams(window.location.search).get("bookingCode");
  if (queryCode) {
    codeInput.value = queryCode;
  }

  function setText(id, value) {
    document.getElementById(id).textContent = value || "—";
  }

  function renderAppointment(appointment) {
    currentAppointment = appointment;
    const status = EasyDoctor.normalizedStatus(appointment.status);
    setText("result-code", appointment.bookingCode);
    setText("result-doctor", EasyDoctor.doctorName(appointment));
    setText("result-specialty", EasyDoctor.doctorSpecialty(appointment));
    setText("result-center", EasyDoctor.medicalCenterLabel(appointment));
    setText("result-date", EasyDoctor.formatSlotDate(appointment));
    setText("result-patient", appointment.patientName);
    setText("result-email", appointment.patientEmail);
    setText("result-phone", appointment.patientPhone);
    setText("result-cost", EasyDoctor.formatCurrency(appointment.cost));
    document.getElementById("result-cost-row").hidden = status === "CANCELLED";

    const cancellationRow = document.getElementById("result-cancellation-row");
    const cancellationReason = String(appointment.cancellationReason || "").trim();
    cancellationRow.hidden = !cancellationReason;
    setText("result-cancellation", cancellationReason);

    const notesRow = document.getElementById("result-notes-row");
    const notes = String(appointment.notes || "").trim();
    notesRow.hidden = !notes;
    setText("result-notes", notes);

    const statusElement = document.getElementById("result-status");
    statusElement.className = "badge " + EasyDoctor.statusClass(status);
    statusElement.textContent = EasyDoctor.statusLabel(status);

    cancelButton.hidden = status === "CANCELLED" || status === "CANCELED" || status === "COMPLETED";
    cancelButton.disabled = false;
    EasyDoctor.setStatus(cancelMessage, "", "");
    result.hidden = false;
    result.focus();
  }

  function accountAppointmentCard(appointment) {
    const card = EasyDoctor.createElement("article", "appointment-card compact-card");
    const head = EasyDoctor.createElement("div", "appointment-head");
    const title = EasyDoctor.createElement("div");
    title.append(
      EasyDoctor.createElement("h3", "", EasyDoctor.doctorSpecialty(appointment)),
      EasyDoctor.createElement("p", "", EasyDoctor.doctorName(appointment))
    );
    const badge = EasyDoctor.createElement("span", "badge " + EasyDoctor.statusClass(appointment.status),
      EasyDoctor.statusLabel(appointment.status));
    head.append(title, badge);
    const details = EasyDoctor.createElement("p", "appointment-meta",
      EasyDoctor.formatSlotDate(appointment) + " · " + EasyDoctor.medicalCenterLabel(appointment));
    const code = EasyDoctor.createElement("p", "appointment-meta", "Codice " + appointment.bookingCode);
    const open = EasyDoctor.createElement("button", "button button-outline button-small", "Apri dettaglio");
    open.type = "button";
    open.addEventListener("click", function () {
      codeInput.value = appointment.bookingCode;
      emailInput.value = appointment.patientEmail || accountEmail;
      lookup();
    });
    card.append(head, details, code);
    if (EasyDoctor.normalizedStatus(appointment.status) !== "CANCELLED") {
      card.append(EasyDoctor.createElement("p", "appointment-cost",
        "Costo visita: " + EasyDoctor.formatCurrency(appointment.cost)));
    }
    if (appointment.cancellationReason) {
      card.append(EasyDoctor.createElement("p", "cancellation-reason",
        "Motivazione: " + appointment.cancellationReason));
    }
    card.append(open);
    return card;
  }

  async function loadAccountAppointments(account) {
    accountEmail = account.email || "";
    accountSection.hidden = false;
    accountList.replaceChildren();
    EasyDoctor.setStatus(accountStatus, "loading", "Caricamento delle visite associate al tuo account…");
    try {
      const appointments = EasyDoctor.asList(await EasyDoctor.authRequest("/api/user/appointments"));
      appointments.forEach(function (appointment) {
        accountList.append(accountAppointmentCard(appointment));
      });
      EasyDoctor.setStatus(accountStatus, appointments.length ? "" : "info",
        appointments.length ? "" : "Non risultano ancora visite associate al tuo account.");
    } catch (error) {
      EasyDoctor.setStatus(accountStatus, "error", EasyDoctor.errorMessage(error,
        "Non è stato possibile recuperare le visite del tuo account."));
    }
  }

  async function lookup() {
    const credentials = {
      bookingCode: codeInput.value.trim(),
      email: emailInput.value.trim()
    };
    lookupCredentials = credentials;
    result.hidden = true;
    submitButton.disabled = true;
    submitButton.textContent = "Ricerca in corso…";
    EasyDoctor.setStatus(lookupMessage, "loading", "Ricerca della prenotazione…");
    try {
      const appointment = await EasyDoctor.request("/api/public/appointments/lookup", {
        method: "POST",
        body: JSON.stringify(credentials)
      });
      renderAppointment(appointment);
      EasyDoctor.setStatus(lookupMessage, "", "");
    } catch (error) {
      if (error.status === 404) {
        EasyDoctor.setStatus(lookupMessage, "error", "Nessuna prenotazione trovata. Controlla codice ed email.");
      } else {
        EasyDoctor.setStatus(lookupMessage, "error", EasyDoctor.errorMessage(error, "Non è stato possibile cercare la prenotazione."));
      }
    } finally {
      submitButton.disabled = false;
      submitButton.textContent = "Cerca prenotazione";
    }
  }

  form.addEventListener("submit", function (event) {
    event.preventDefault();
    if (!form.checkValidity()) {
      form.reportValidity();
      EasyDoctor.setStatus(lookupMessage, "error", "Inserisci il codice prenotazione e un indirizzo email valido.");
      return;
    }
    lookup();
  });

  cancelButton.addEventListener("click", async function () {
    if (!lookupCredentials || !currentAppointment) {
      return;
    }
    if (!window.confirm("Vuoi annullare questa prenotazione? L’operazione non può essere annullata.")) {
      return;
    }

    cancelButton.disabled = true;
    cancelButton.textContent = "Annullamento…";
    EasyDoctor.setStatus(cancelMessage, "loading", "Annullamento della prenotazione in corso…");
    try {
      const updated = await EasyDoctor.request("/api/public/appointments/cancel", {
        method: "POST",
        body: JSON.stringify(lookupCredentials)
      });
      renderAppointment(updated || Object.assign({}, currentAppointment, { status: "CANCELLED" }));
      EasyDoctor.setStatus(cancelMessage, "success", "La prenotazione è stata annullata correttamente.");
      cancelButton.hidden = true;
      if (!accountSection.hidden) await loadAccountAppointments({ email: accountEmail });
    } catch (error) {
      if (error.status === 409) {
        EasyDoctor.setStatus(cancelMessage, "error", "La prenotazione non può più essere annullata.");
      } else {
        EasyDoctor.setStatus(cancelMessage, "error", EasyDoctor.errorMessage(error, "Non è stato possibile annullare la prenotazione."));
      }
      cancelButton.disabled = false;
    } finally {
      cancelButton.textContent = "Annulla prenotazione";
    }
  });

  EasyDoctor.whenAuthReady().then(function (account) {
    if (account && account.role === "USER") loadAccountAppointments(account);
  });
  window.addEventListener("easydoctor:authchange", function (event) {
    if (!event.detail) {
      accountList.replaceChildren();
      accountSection.hidden = true;
    }
  });
}());
