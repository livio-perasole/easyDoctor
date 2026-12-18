package it.projectwork.easydoctor.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import it.projectwork.easydoctor.dto.AppointmentResponse;
import it.projectwork.easydoctor.dto.FinancialSummaryResponse;
import it.projectwork.easydoctor.service.UserService;
import jakarta.validation.constraints.Positive;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/user")
@Validated
@SecurityRequirement(name = "sessionCookie")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) { this.userService = userService; }

    @GetMapping("/appointments")
    public List<AppointmentResponse> appointments(Authentication authentication) {
        return userService.appointments(authentication.getName());
    }

    @GetMapping("/financial-summary")
    public FinancialSummaryResponse financialSummary(Authentication authentication) {
        return userService.financialSummary(authentication.getName());
    }

    @PatchMapping("/appointments/{id}/cancel")
    public AppointmentResponse cancel(Authentication authentication, @PathVariable @Positive Long id) {
        return userService.cancel(authentication.getName(), id);
    }
}
