package it.projectwork.easydoctor.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import it.projectwork.easydoctor.constants.AppointmentStatus;
import it.projectwork.easydoctor.dto.AdminSummaryResponse;
import it.projectwork.easydoctor.dto.AppointmentResponse;
import it.projectwork.easydoctor.dto.AccountMeResponse;
import it.projectwork.easydoctor.dto.AppointmentStatusUpdateRequest;
import it.projectwork.easydoctor.dto.CreateDoctorRequest;
import it.projectwork.easydoctor.dto.DoctorActiveRequest;
import it.projectwork.easydoctor.dto.DoctorAdminResponse;
import it.projectwork.easydoctor.dto.UpdateDoctorRequest;
import it.projectwork.easydoctor.dto.FinancialSummaryResponse;
import it.projectwork.easydoctor.service.AdminService;
import it.projectwork.easydoctor.service.AccountService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@Validated
@SecurityRequirement(name = "sessionCookie")
public class AdminController {
    private final AdminService adminService;
    private final AccountService accountService;

    public AdminController(AdminService adminService, AccountService accountService) {
        this.adminService = adminService;
        this.accountService = accountService;
    }

    @GetMapping("/me")
    public AccountMeResponse me(Authentication authentication) {
        return accountService.me(authentication.getName());
    }

    @GetMapping("/summary")
    public AdminSummaryResponse summary() { return adminService.getSummary(); }

    @GetMapping("/financial-summary")
    public FinancialSummaryResponse financialSummary() { return adminService.getFinancialSummary(); }

    @GetMapping("/appointments")
    public List<AppointmentResponse> appointments(
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return adminService.getAppointments(status, doctorId, date);
    }

    @PatchMapping("/appointments/{id}/status")
    public AppointmentResponse updateStatus(@PathVariable @Positive Long id,
                                            @Valid @RequestBody AppointmentStatusUpdateRequest request) {
        return adminService.updateStatus(id, request.status());
    }

    @GetMapping("/doctors")
    public List<DoctorAdminResponse> doctors() { return adminService.getDoctors(); }

    @PostMapping("/doctors")
    @ResponseStatus(HttpStatus.CREATED)
    public DoctorAdminResponse createDoctor(@Valid @RequestBody CreateDoctorRequest request) {
        return adminService.createDoctor(request);
    }

    @PatchMapping("/doctors/{id}")
    public DoctorAdminResponse updateDoctor(@PathVariable @Positive Long id,
                                            @Valid @RequestBody UpdateDoctorRequest request) {
        return adminService.updateDoctor(id, request);
    }

    @PatchMapping("/doctors/{id}/active")
    public DoctorAdminResponse setDoctorActive(@PathVariable @Positive Long id,
                                               @Valid @RequestBody DoctorActiveRequest request) {
        return adminService.setDoctorActive(id, request.active());
    }
}
