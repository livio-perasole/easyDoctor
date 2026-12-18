package it.projectwork.easydoctor.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import it.projectwork.easydoctor.constants.AppointmentStatus;
import it.projectwork.easydoctor.dto.AppointmentActionRequest;
import it.projectwork.easydoctor.dto.AppointmentResponse;
import it.projectwork.easydoctor.dto.AvailabilityRequest;
import it.projectwork.easydoctor.dto.SlotResponse;
import it.projectwork.easydoctor.dto.MedicalReportResponse;
import it.projectwork.easydoctor.dto.FinancialSummaryResponse;
import it.projectwork.easydoctor.service.DoctorService;
import it.projectwork.easydoctor.service.ReportService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/doctor")
@Validated
@SecurityRequirement(name = "sessionCookie")
public class DoctorController {
    private final DoctorService doctorService;
    private final ReportService reportService;

    public DoctorController(DoctorService doctorService, ReportService reportService) {
        this.doctorService = doctorService;
        this.reportService = reportService;
    }

    @GetMapping("/appointments")
    public List<AppointmentResponse> appointments(Authentication authentication,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) AppointmentStatus status) {
        return doctorService.appointments(authentication.getName(), date, status);
    }

    @GetMapping("/financial-summary")
    public FinancialSummaryResponse financialSummary(Authentication authentication) {
        return doctorService.financialSummary(authentication.getName());
    }

    @PatchMapping("/appointments/{id}/status")
    public AppointmentResponse updateAppointment(Authentication authentication, @PathVariable @Positive Long id,
                                                  @Valid @RequestBody AppointmentActionRequest request) {
        return doctorService.updateAppointment(authentication.getName(), id, request);
    }

    @GetMapping("/availability")
    public List<SlotResponse> availability(Authentication authentication) {
        return doctorService.availability(authentication.getName());
    }

    @PostMapping("/availability")
    @ResponseStatus(HttpStatus.CREATED)
    public SlotResponse addAvailability(Authentication authentication,
                                        @Valid @RequestBody AvailabilityRequest request) {
        return doctorService.addAvailability(authentication.getName(), request);
    }

    @DeleteMapping("/availability/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeAvailability(Authentication authentication, @PathVariable @Positive Long id) {
        doctorService.removeAvailability(authentication.getName(), id);
    }

    @PostMapping(value = "/appointments/{id}/reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public List<MedicalReportResponse> uploadReports(Authentication authentication,
            @PathVariable @Positive Long id, @RequestPart("files") List<MultipartFile> files) {
        return reportService.upload(authentication.getName(), id, files);
    }

    @DeleteMapping("/reports/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReport(Authentication authentication, @PathVariable @Positive Long id) {
        reportService.delete(authentication.getName(), id);
    }
}
