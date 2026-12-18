(function () {
  "use strict";

  const form = document.getElementById("register-form");
  const message = document.getElementById("register-message");
  const button = document.getElementById("register-submit");
  const password = document.getElementById("password");
  const confirmation = document.getElementById("confirm-password");
  const loginUrl = "admin.html" + location.search + location.hash;
  document.getElementById("login-link").href = loginUrl;

  form.addEventListener("submit", async function (event) {
    event.preventDefault();
    if (!form.checkValidity()) { form.reportValidity(); return; }
    if (password.value !== confirmation.value) {
      EasyDoctor.setStatus(message, "error", "Le password non coincidono.");
      confirmation.focus();
      return;
    }

    button.disabled = true;
    EasyDoctor.setStatus(message, "", "");
    try {
      await EasyDoctor.request("/api/account/register", {
        method: "POST",
        body: JSON.stringify({
          firstName: document.getElementById("first-name").value.trim(),
          lastName: document.getElementById("last-name").value.trim(),
          email: document.getElementById("email").value.trim(),
          password: password.value
        })
      });
      location.replace(loginUrl);
    } catch (error) {
      EasyDoctor.setStatus(message, "error", EasyDoctor.errorMessage(error));
      button.disabled = false;
    }
  });

  EasyDoctor.whenAuthReady().then(function (account) {
    if (account) location.replace(loginUrl);
    else button.disabled = false;
  }).catch(function (error) {
    EasyDoctor.setStatus(message, "error", EasyDoctor.errorMessage(error));
    button.disabled = false;
  });
}());
