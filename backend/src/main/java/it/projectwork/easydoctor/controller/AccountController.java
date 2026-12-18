package it.projectwork.easydoctor.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import it.projectwork.easydoctor.dto.AccountMeResponse;
import it.projectwork.easydoctor.dto.LoginRequest;
import it.projectwork.easydoctor.dto.RegisterRequest;
import it.projectwork.easydoctor.service.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/account")
public class AccountController {
    private static final HttpSessionSecurityContextRepository SECURITY_CONTEXT_REPOSITORY =
            new HttpSessionSecurityContextRepository();

    private final AccountService accountService;
    private final AuthenticationManager authenticationManager;

    public AccountController(AccountService accountService, AuthenticationManager authenticationManager) {
        this.accountService = accountService;
        this.authenticationManager = authenticationManager;
    }

    @PostMapping("/login")
    public AccountMeResponse login(@Valid @RequestBody LoginRequest credentials, HttpServletRequest request,
                                   HttpServletResponse response) {
        return authenticate(credentials.username().trim(), credentials.password(), request, response);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountMeResponse register(@Valid @RequestBody RegisterRequest registration, HttpServletRequest request,
                                      HttpServletResponse response) {
        String username = accountService.register(registration);
        return authenticate(username, registration.password(), request, response);
    }

    private AccountMeResponse authenticate(String username, String password, HttpServletRequest request,
                                           HttpServletResponse response) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(username, password));
        HttpSession previousSession = request.getSession(false);
        if (previousSession != null) {
            previousSession.invalidate();
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        SECURITY_CONTEXT_REPOSITORY.saveContext(context, request, response);
        return accountService.me(authentication.getName());
    }

    @GetMapping("/me")
    @SecurityRequirement(name = "sessionCookie")
    public AccountMeResponse me(Authentication authentication) {
        return accountService.me(authentication.getName());
    }
}
