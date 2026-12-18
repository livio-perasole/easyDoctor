package it.projectwork.easydoctor.controller;

import it.projectwork.easydoctor.dto.AppointmentResponse;
import it.projectwork.easydoctor.dto.BookingLookupRequest;
import it.projectwork.easydoctor.dto.CreateAppointmentRequest;
import it.projectwork.easydoctor.dto.DoctorResponse;
import it.projectwork.easydoctor.dto.HealthResponse;
import it.projectwork.easydoctor.dto.MedicalCenterResponse;
import it.projectwork.easydoctor.dto.SlotResponse;
import it.projectwork.easydoctor.dto.SpecializationResponse;
import it.projectwork.easydoctor.constants.MedicalSpecialization;
import it.projectwork.easydoctor.service.AppointmentService;
import it.projectwork.easydoctor.service.CatalogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.validation.annotation.Validated;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/public")
@Validated
public class PublicController {

    private final CatalogService catalogService;
    private final AppointmentService appointmentService;

    public PublicController(CatalogService catalogService, AppointmentService appointmentService) {
        this.catalogService = catalogService;
        this.appointmentService = appointmentService;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        return new HealthResponse("UP", Instant.now());
    }

    @GetMapping("/doctors")
    public List<DoctorResponse> doctors(@RequestParam(required = false) MedicalSpecialization specialization,
                                        @RequestParam(required = false) @Positive Long medicalCenterId) {
        return catalogService.getActiveDoctors(specialization, medicalCenterId);
    }

    @GetMapping("/medical-centers")
    public List<MedicalCenterResponse> medicalCenters(
            @RequestParam(required = false) MedicalSpecialization specialization) {
        return catalogService.getActiveMedicalCenters(specialization);
    }

    @GetMapping("/specializations")
    public List<SpecializationResponse> specializations() {
        return catalogService.getSpecializations();
    }

    @GetMapping("/slots")
    public List<SlotResponse> slots(
            @RequestParam @Positive(message = "L'identificativo del medico non è valido") Long doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return catalogService.getAvailableSlots(doctorId, date);
    }

    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse createAppointment(Authentication authentication,
                                                 @Valid @RequestBody CreateAppointmentRequest request) {
        return appointmentService.create(authentication.getName(), request);
    }

    @PostMapping("/appointments/lookup")
    public AppointmentResponse lookupAppointment(@Valid @RequestBody BookingLookupRequest request) {
        return appointmentService.lookup(request);
    }

    @PostMapping("/appointments/cancel")
    public AppointmentResponse cancelAppointment(@Valid @RequestBody BookingLookupRequest request) {
        return appointmentService.cancel(request);
    }
}
