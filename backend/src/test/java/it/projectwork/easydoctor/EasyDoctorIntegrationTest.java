package it.projectwork.easydoctor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.projectwork.easydoctor.constants.AppointmentStatus;
import it.projectwork.easydoctor.entity.Appointment;
import it.projectwork.easydoctor.entity.Doctor;
import it.projectwork.easydoctor.entity.TimeSlot;
import it.projectwork.easydoctor.entity.UserAccount;
import it.projectwork.easydoctor.repository.AppointmentRepository;
import it.projectwork.easydoctor.repository.DoctorRepository;
import it.projectwork.easydoctor.repository.TimeSlotRepository;
import it.projectwork.easydoctor.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpSession;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EasyDoctorIntegrationTest {

    private static final ZoneId ROME = ZoneId.of("Europe/Rome");
    private static final String DOCTOR_USER = "giulia.bianchi@easydoctor.it";
    private static final String OTHER_DOCTOR_USER = "marco.rossi@easydoctor.it";
    private static final String USER = "paziente@easydoctor.it";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private TimeSlotRepository timeSlotRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Test
    void publicHealthDoctorsAndSlotsAreAvailableWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/public/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.timestamp").exists());

        MvcResult doctorsResult = mockMvc.perform(get("/api/public/doctors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].name").isNotEmpty())
                .andExpect(jsonPath("$[0].consultationFee").isNumber())
                .andReturn();

        long doctorId = objectMapper.readTree(doctorsResult.getResponse().getContentAsString()).get(0).get("id").asLong();
        AvailableSlot available = findAvailableSlot(doctorId);
        assertThat(available.slot().get("doctor").get("id").asLong()).isEqualTo(doctorId);
        assertThat(Duration.between(
                LocalDateTime.parse(available.slot().get("startAt").asText()),
                LocalDateTime.parse(available.slot().get("endAt").asText())))
                .isEqualTo(Duration.ofMinutes(60));
    }

    @Test
    void bookingCatalogFiltersCentersAndDoctorsBySpecialization() throws Exception {
        MvcResult centersResult = mockMvc.perform(get("/api/public/medical-centers")
                        .param("specialization", "CARDIOLOGY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").isNotEmpty())
                .andExpect(jsonPath("$[0].address").isNotEmpty())
                .andExpect(jsonPath("$[0].latitude").isNumber())
                .andExpect(jsonPath("$[0].longitude").isNumber())
                .andExpect(jsonPath("$[0].specializations[?(@.code == 'CARDIOLOGY')]").exists())
                .andReturn();
        long centerId = objectMapper.readTree(centersResult.getResponse().getContentAsString()).get(0).get("id").asLong();

        mockMvc.perform(get("/api/public/doctors")
                        .param("specialization", "CARDIOLOGY")
                        .param("medicalCenterId", String.valueOf(centerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].specialization").value("CARDIOLOGY"))
                .andExpect(jsonPath("$[0].medicalCenter.id").value(centerId))
                .andExpect(jsonPath("$[0].medicalCenter.address").isNotEmpty());

        mockMvc.perform(get("/api/public/doctors")
                        .param("specialization", "ORTHOPEDICS")
                        .param("medicalCenterId", String.valueOf(centerId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void corsAllowsOnlyConfiguredFrontendOrigin() throws Exception {
        mockMvc.perform(get("/api/public/health").header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));

        mockMvc.perform(get("/api/public/health").header("Origin", "https://example.org"))
                .andExpect(status().isForbidden());
    }

    @Test
    void sessionLoginProtectsBookingAssociatesPatientAndLogoutInvalidatesSession() throws Exception {
        AvailableSlot available = findAnyAvailableSlot();
        String bookingRequest = createRequest(available.slot().get("id").asLong(), "Mario Esposito", USER);

        mockMvc.perform(post("/api/public/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingRequest))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/public/appointments")
                        .with(user(DOCTOR_USER).roles("DOCTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingRequest))
                .andExpect(status().isForbidden());

        MvcResult loginResult = mockMvc.perform(post("/api/account/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + USER + "\",\"password\":\"User123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        mockMvc.perform(get("/api/account/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(USER));
        MvcResult appointmentResult = mockMvc.perform(post("/api/public/appointments")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingRequest))
                .andExpect(status().isCreated())
                .andReturn();
        long appointmentId = objectMapper.readTree(appointmentResult.getResponse().getContentAsString())
                .get("id").asLong();
        mockMvc.perform(get("/api/user/appointments").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + appointmentId + ")].id")
                        .value(org.hamcrest.Matchers.contains((int) appointmentId)));

        mockMvc.perform(post("/api/account/logout").session(session))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/account/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registrationCreatesPatientSessionAndAllowsBooking() throws Exception {
        String email = "nuovo.paziente@example.test";
        String password = "NuovoPaziente123!";
        String registration = objectMapper.writeValueAsString(Map.of(
                "email", "Nuovo.Paziente@example.test", "firstName", "Anna", "lastName", "Verdi",
                "password", password));

        MvcResult registered = mockMvc.perform(post("/api/account/register")
                        .contentType(MediaType.APPLICATION_JSON).content(registration))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(email))
                .andExpect(jsonPath("$.displayName").value("Anna Verdi"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) registered.getRequest().getSession(false);
        assertThat(session).isNotNull();
        assertThat(userAccountRepository.findByUsernameIgnoreCase(email).orElseThrow().getPasswordHash())
                .startsWith("$2").isNotEqualTo(password);

        mockMvc.perform(get("/api/account/me").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
        mockMvc.perform(get("/api/admin/appointments").session(session))
                .andExpect(status().isForbidden());

        String duplicate = objectMapper.writeValueAsString(Map.of(
                "email", email, "firstName", "Altro", "lastName", "Nome", "password", "AltraPassword123!"));
        mockMvc.perform(post("/api/account/register")
                        .contentType(MediaType.APPLICATION_JSON).content(duplicate))
                .andExpect(status().isConflict());

        AvailableSlot available = findAnyAvailableSlot();
        MvcResult booked = mockMvc.perform(post("/api/public/appointments").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRequest(available.slot().get("id").asLong(), "Anna Verdi", email)))
                .andExpect(status().isCreated()).andReturn();
        int appointmentId = objectMapper.readTree(booked.getResponse().getContentAsString()).get("id").asInt();
        mockMvc.perform(get("/api/user/appointments").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(appointmentId));

        mockMvc.perform(post("/api/account/logout").session(session)).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/account/login").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", email, "password", password))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.displayName").value("Anna Verdi"));
    }

    @Test
    void registrationRejectsInvalidOrReservedAccountData() throws Exception {
        mockMvc.perform(post("/api/account/register").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "invalid", "firstName", "Anna",
                                "lastName", "Verdi", "password", "short"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/account/register").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "admin@easydoctor.it", "firstName", "Anna",
                                "lastName", "Verdi", "password", "Password123!"))))
                .andExpect(status().isConflict());
    }

    @Test
    void expiredRequestedAppointmentIsAutomaticallyCancelledInPatientHistory() throws Exception {
        Doctor doctor = doctorRepository.findByNameIgnoreCase("Dott.ssa Elena Conti").orElseThrow();
        UserAccount patient = userAccountRepository.findByUsernameIgnoreCase(USER).orElseThrow();
        LocalDateTime startAt = LocalDateTime.of(2020, 1, 15, 9, 0);
        TimeSlot slot = timeSlotRepository.saveAndFlush(
                new TimeSlot(doctor, startAt, startAt.plus(TimeSlot.VISIT_DURATION), true));
        Appointment appointment = appointmentRepository.saveAndFlush(new Appointment(
                "ED-EXPIRED-TEST", slot, patient, "Mario Esposito", USER, "+39 333 0000000",
                null, doctor.getConsultationFee(), AppointmentStatus.REQUESTED, startAt.minusDays(1)));

        mockMvc.perform(get("/api/user/appointments").with(user(USER).roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + appointment.getId() + ")].status")
                        .value(org.hamcrest.Matchers.contains("CANCELLED")))
                .andExpect(jsonPath("$[?(@.id == " + appointment.getId() + ")].cancellationReason")
                        .value(org.hamcrest.Matchers.contains(
                                "Annullata automaticamente: data e ora dell'appuntamento trascorse")));

        assertThat(appointmentRepository.findById(appointment.getId()).orElseThrow().getStatus())
                .isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(timeSlotRepository.findById(slot.getId()).orElseThrow().isBooked()).isFalse();
    }

    @Test
    void sameSlotCannotBeBookedTwice() throws Exception {
        AvailableSlot available = findAnyAvailableSlot();
        String firstRequest = createRequest(available.slot().get("id").asLong(), "Mario Rossi", "mario@example.test");
        String secondRequest = createRequest(available.slot().get("id").asLong(), "Luisa Verdi", "luisa@example.test");

        mockMvc.perform(post("/api/public/appointments")
.with(user(USER).roles("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(firstRequest))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.bookingCode").value(org.hamcrest.Matchers.startsWith("ED-")))
                .andExpect(jsonPath("$.slot.id").value(available.slot().get("id").asLong()));

        mockMvc.perform(post("/api/public/appointments")
.with(user(USER).roles("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(secondRequest))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Lo slot è già stato prenotato"));
    }

    @Test
    void appointmentCanBeLookedUpAndCancelledAndSlotBecomesAvailableAgain() throws Exception {
        AvailableSlot available = findAnyAvailableSlot();
        String email = "anna@example.test";
        MvcResult createdResult = mockMvc.perform(post("/api/public/appointments")
.with(user(USER).roles("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRequest(available.slot().get("id").asLong(), "Anna Neri", email)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode created = objectMapper.readTree(createdResult.getResponse().getContentAsString());
        String bookingCode = created.get("bookingCode").asText();
        String lookupBody = objectMapper.writeValueAsString(Map.of("bookingCode", bookingCode, "email", email));

        mockMvc.perform(post("/api/public/appointments/lookup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(lookupBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingCode").value(bookingCode))
                .andExpect(jsonPath("$.patientEmail").value(email))
                .andExpect(jsonPath("$.slot.doctor.name").isNotEmpty());

        mockMvc.perform(post("/api/public/appointments/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(lookupBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        MvcResult slotsResult = mockMvc.perform(get("/api/public/slots")
                        .param("doctorId", String.valueOf(available.doctorId()))
                        .param("date", available.date().toString()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode slots = objectMapper.readTree(slotsResult.getResponse().getContentAsString());
        boolean present = false;
        for (JsonNode slot : slots) {
            present |= slot.get("id").asLong() == available.slot().get("id").asLong();
        }
        assertThat(present).isTrue();

        mockMvc.perform(post("/api/public/appointments")
.with(user(USER).roles("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRequest(available.slot().get("id").asLong(),
                                "Nuovo Paziente", "nuovo@example.test")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.bookingCode").value(org.hamcrest.Matchers.not(bookingCode)));
    }

    @Test
    void adminEndpointsRequireAuthenticationAndAcceptSeededAdmin() throws Exception {
        mockMvc.perform(get("/api/admin/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/admin/summary"));

        mockMvc.perform(get("/api/admin/me").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        mockMvc.perform(get("/api/admin/summary").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").isNumber())
                .andExpect(jsonPath("$.availableFutureSlots").isNumber());

        mockMvc.perform(get("/api/admin/financial-summary").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").isNumber())
                .andExpect(jsonPath("$.completed").isNumber())
                .andExpect(jsonPath("$.scheduled").isNumber())
                .andExpect(jsonPath("$.cancelled").isNumber());
    }

    @Test
    void adminCanFollowOnlyAllowedStatusTransitions() throws Exception {
        AvailableSlot available = findAnyAvailableSlot();
        MvcResult createdResult = mockMvc.perform(post("/api/public/appointments")
.with(user(USER).roles("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRequest(available.slot().get("id").asLong(), "Paolo Blu", "paolo@example.test")))
                .andExpect(status().isCreated())
                .andReturn();
        long appointmentId = objectMapper.readTree(createdResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/admin/appointments")
                        .with(user("admin").roles("ADMIN"))
                        .param("status", "REQUESTED")
                        .param("doctorId", String.valueOf(available.doctorId()))
                        .param("date", available.date().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + appointmentId + ")].id")
                        .value(org.hamcrest.Matchers.contains((int) appointmentId)));

        mockMvc.perform(patch("/api/admin/appointments/{id}/status", appointmentId)
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(patch("/api/admin/appointments/{id}/status", appointmentId)
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REQUESTED\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/admin/appointments/{id}/status", appointmentId)
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void rolesAreEnforcedByBackendAndAccountEndpointIsRoleAware() throws Exception {
        mockMvc.perform(get("/api/account/me").with(user(DOCTOR_USER).roles("DOCTOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("DOCTOR"))
                .andExpect(jsonPath("$.doctorId").isNumber());

        mockMvc.perform(get("/api/admin/summary").with(user(DOCTOR_USER).roles("DOCTOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/doctor/appointments").with(user(USER).roles("USER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/user/appointments").with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/doctor/financial-summary").with(user(DOCTOR_USER).roles("DOCTOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").isNumber());
        mockMvc.perform(get("/api/user/financial-summary").with(user(USER).roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").isNumber());
    }

    @Test
    void adminCreatesUpdatesAndLogicallyDeactivatesDoctor() throws Exception {
        String username = "nuovo.medico@example.test";
        String createBody = objectMapper.writeValueAsString(Map.of(
                "name", "Dott. Nuovo Medico",
                "username", username,
                "password", "Password123!",
                "specialization", "RADIOLOGY",
                "bio", "Specialista di radiologia diagnostica.",
                "consultationFee", 95.00
        ));
        MvcResult createdResult = mockMvc.perform(post("/api/admin/doctors")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.specialization").value("RADIOLOGY"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn();
        long id = objectMapper.readTree(createdResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/admin/doctors/{id}", id)
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Dott. Medico Aggiornato\",\"specialization\":\"NEUROLOGY\",\"bio\":\"Profilo aggiornato.\",\"consultationFee\":105.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.specialization").value("NEUROLOGY"))
                .andExpect(jsonPath("$.consultationFee").value(105.00));

        mockMvc.perform(patch("/api/admin/doctors/{id}/active", id)
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(post("/api/account/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void doctorAvailabilityRejectsOverlapAndOtherDoctorCannotDeleteIt() throws Exception {
        LocalDate date = LocalDate.now(ROME).plusDays(20);
        String body = objectMapper.writeValueAsString(Map.of(
                "date", date.toString(), "startTime", "10:00", "endTime", "11:00"));
        MvcResult createdResult = mockMvc.perform(post("/api/doctor/availability")
                        .with(user(DOCTOR_USER).roles("DOCTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.booked").value(false))
                .andExpect(jsonPath("$.endAt").value(date + "T11:00:00"))
                .andReturn();
        long slotId = objectMapper.readTree(createdResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/doctor/availability")
                        .with(user(DOCTOR_USER).roles("DOCTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "date", date.toString(), "startTime", "12:00", "endTime", "12:45"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("La visita deve durare 60 minuti"));

        mockMvc.perform(post("/api/doctor/availability")
                        .with(user(DOCTOR_USER).roles("DOCTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "date", date.toString(), "startTime", "10:30", "endTime", "11:30"))))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/doctor/availability/{id}", slotId)
                        .with(user(OTHER_DOCTOR_USER).roles("DOCTOR")))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/doctor/availability/{id}", slotId)
                        .with(user(DOCTOR_USER).roles("DOCTOR")))
                .andExpect(status().isNoContent());
    }

    @Test
    void doctorCanManageOnlyOwnAppointmentAndCancellationReasonReachesUser() throws Exception {
        MvcResult doctorsResult = mockMvc.perform(get("/api/public/doctors").param("specialization", "CARDIOLOGY"))
                .andExpect(status().isOk()).andReturn();
        long doctorId = objectMapper.readTree(doctorsResult.getResponse().getContentAsString()).get(0).get("id").asLong();
        AvailableSlot available = findAvailableSlot(doctorId);
        MvcResult createdResult = mockMvc.perform(post("/api/public/appointments")
.with(user(USER).roles("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRequest(available.slot().get("id").asLong(), "Mario Esposito", USER)))
                .andExpect(status().isCreated()).andReturn();
        long appointmentId = objectMapper.readTree(createdResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/doctor/appointments/{id}/status", appointmentId)
                        .with(user(OTHER_DOCTOR_USER).roles("DOCTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/doctor/appointments/{id}/status", appointmentId)
                        .with(user(DOCTOR_USER).roles("DOCTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\",\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/doctor/appointments/{id}/status", appointmentId)
                        .with(user(DOCTOR_USER).roles("DOCTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\",\"reason\":\"Imprevisto clinico\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationReason").value("Imprevisto clinico"));

        mockMvc.perform(get("/api/user/appointments").with(user(USER).roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + appointmentId + ")].cancellationReason")
                        .value(org.hamcrest.Matchers.contains("Imprevisto clinico")));
    }

    @Test
    void completedVisitReportsRespectDoctorPatientAndAdminPermissions() throws Exception {
        MvcResult doctorsResult = mockMvc.perform(get("/api/public/doctors").param("specialization", "CARDIOLOGY"))
                .andExpect(status().isOk()).andReturn();
        long doctorId = objectMapper.readTree(doctorsResult.getResponse().getContentAsString()).get(0).get("id").asLong();
        AvailableSlot available = findAvailableSlot(doctorId);
        MvcResult createdResult = mockMvc.perform(post("/api/public/appointments")
.with(user(USER).roles("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRequest(available.slot().get("id").asLong(), "Mario Esposito", USER)))
                .andExpect(status().isCreated()).andReturn();
        long appointmentId = objectMapper.readTree(createdResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/doctor/appointments/{id}/status", appointmentId)
                        .with(user(DOCTOR_USER).roles("DOCTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/doctor/appointments/{id}/status", appointmentId)
                        .with(user(DOCTOR_USER).roles("DOCTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk());

        MockMultipartFile report = new MockMultipartFile("files", "referto-cardiologico.pdf",
                MediaType.APPLICATION_PDF_VALUE, "%PDF-1.4 referto test".getBytes());
        mockMvc.perform(multipart("/api/doctor/appointments/{id}/reports", appointmentId)
                        .file(report)
                        .with(user(OTHER_DOCTOR_USER).roles("DOCTOR")))
                .andExpect(status().isNotFound());
        MvcResult uploadResult = mockMvc.perform(multipart("/api/doctor/appointments/{id}/reports", appointmentId)
                        .file(report)
                        .with(user(DOCTOR_USER).roles("DOCTOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].filename").value("referto-cardiologico.pdf"))
                .andReturn();
        long reportId = objectMapper.readTree(uploadResult.getResponse().getContentAsString()).get(0).get("id").asLong();

        mockMvc.perform(get("/api/user/appointments").with(user(USER).roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + appointmentId + ")].reports[0].id")
                        .value(org.hamcrest.Matchers.contains((int) reportId)));
        mockMvc.perform(get("/api/reports/{id}", reportId).with(user(USER).roles("USER")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("referto-cardiologico.pdf")));
        mockMvc.perform(get("/api/reports/{id}", reportId).with(user(OTHER_DOCTOR_USER).roles("DOCTOR")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/reports/{id}", reportId).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/reports/{id}", reportId))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/doctor/reports/{id}", reportId)
                        .with(user(OTHER_DOCTOR_USER).roles("DOCTOR")))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/doctor/reports/{id}", reportId)
                        .with(user(DOCTOR_USER).roles("DOCTOR")))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/reports/{id}", reportId).with(user(USER).roles("USER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void unsupportedRequestsKeepTheirHttpSemantics() throws Exception {
        mockMvc.perform(post("/api/public/appointments")
.with(user(USER).roles("USER"))
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("not-json"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415));

        mockMvc.perform(get("/api/public/appointments"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", org.hamcrest.Matchers.containsString("POST")))
                .andExpect(jsonPath("$.status").value(405));

        mockMvc.perform(get("/api/public/nonexistent"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get("/api/public/health").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isNotAcceptable());
    }

    @Test
    void invalidPhoneIsRejectedAfterNormalization() throws Exception {
        AvailableSlot available = findAnyAvailableSlot();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("slotId", available.slot().get("id").asLong());
        body.put("patientName", "Telefono Non Valido");
        body.put("patientEmail", "telefono@example.test");
        body.put("patientPhone", "    1");

        mockMvc.perform(post("/api/public/appointments")
.with(user(USER).roles("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Il telefono deve contenere da 5 a 40 caratteri validi"));

        body.put("patientPhone", "+++++");
        mockMvc.perform(post("/api/public/appointments")
.with(user(USER).roles("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Il telefono deve contenere da 5 a 40 caratteri validi"));
    }

    @Test
    void concurrentRequestsCannotBookTheSameSlot() throws Exception {
        AvailableSlot available = findAnyAvailableSlot();
        long slotId = available.slot().get("id").asLong();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = executor.submit(() -> concurrentBooking(
                    createRequest(slotId, "Paziente Uno", "uno@example.test"), ready, start));
            Future<Integer> second = executor.submit(() -> concurrentBooking(
                    createRequest(slotId, "Paziente Due", "due@example.test"), ready, start));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        } finally {
            executor.shutdownNow();
        }
    }

    private AvailableSlot findAnyAvailableSlot() throws Exception {
        MvcResult doctorsResult = mockMvc.perform(get("/api/public/doctors"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode doctors = objectMapper.readTree(doctorsResult.getResponse().getContentAsString());
        for (JsonNode doctor : doctors) {
            try {
                return findAvailableSlot(doctor.get("id").asLong());
            } catch (AssertionError ignored) {
            }
        }
        throw new AssertionError("Nessuno slot disponibile per i medici configurati");
    }

    private AvailableSlot findAvailableSlot(long doctorId) throws Exception {
        LocalDate today = LocalDate.now(ROME);
        for (int offset = 1; offset <= 14; offset++) {
            LocalDate date = today.plusDays(offset);
            if (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }
            MvcResult result = mockMvc.perform(get("/api/public/slots")
                            .param("doctorId", String.valueOf(doctorId))
                            .param("date", date.toString()))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode slots = objectMapper.readTree(result.getResponse().getContentAsString());
            if (!slots.isEmpty()) {
                return new AvailableSlot(doctorId, date, slots.get(0));
            }
        }
        throw new AssertionError("Nessuno slot disponibile per il medico " + doctorId);
    }

    private String createRequest(long slotId, String patientName, String email) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("slotId", slotId);
        body.put("patientName", patientName);
        body.put("patientEmail", email);
        body.put("patientPhone", "+39 333 1234567");
        body.put("notes", "Prima visita");
        return objectMapper.writeValueAsString(body);
    }

    private int concurrentBooking(String body, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        start.await(5, TimeUnit.SECONDS);
        return mockMvc.perform(post("/api/public/appointments")
.with(user(USER).roles("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private record AvailableSlot(long doctorId, LocalDate date, JsonNode slot) {
    }
}
