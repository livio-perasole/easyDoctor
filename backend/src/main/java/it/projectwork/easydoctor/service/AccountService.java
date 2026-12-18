package it.projectwork.easydoctor.service;

import it.projectwork.easydoctor.entity.UserAccount;
import it.projectwork.easydoctor.dto.AccountMeResponse;
import it.projectwork.easydoctor.dto.RegisterRequest;
import it.projectwork.easydoctor.constants.UserRole;
import it.projectwork.easydoctor.exception.BadRequestException;
import it.projectwork.easydoctor.exception.ConflictException;
import it.projectwork.easydoctor.exception.ResourceNotFoundException;
import it.projectwork.easydoctor.repository.UserAccountRepository;
import jakarta.persistence.EntityManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class AccountService {
    private final UserAccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final EntityManager entityManager;

    public AccountService(UserAccountRepository accountRepository, PasswordEncoder passwordEncoder,
                          EntityManager entityManager) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.entityManager = entityManager;
    }

    @Transactional
    public String register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String displayName = request.firstName().trim() + " " + request.lastName().trim();
        if (displayName.length() > 120) {
            throw new BadRequestException("Nome e cognome non possono superare complessivamente 120 caratteri");
        }
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadRequestException("La password supera la lunghezza massima consentita di 72 byte");
        }
        if (accountRepository.existsByUsernameIgnoreCase(email) || accountRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Esiste già un account con questa email");
        }
        entityManager.persist(new UserAccount(email, passwordEncoder.encode(request.password()), UserRole.USER,
                displayName, email, null, null, true));
        return email;
    }

    @Transactional(readOnly = true)
    public AccountMeResponse me(String username) {
        UserAccount account = getAccount(username);
        return new AccountMeResponse(account.getUsername(), account.getDisplayName(), account.getEmail(),
                account.getPhone(), account.getRole().name(),
                account.getDoctor() == null ? null : account.getDoctor().getId());
    }

    @Transactional(readOnly = true)
    public UserAccount getAccount(String username) {
        return accountRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResourceNotFoundException("Account non trovato"));
    }
}
