package it.projectwork.easydoctor.service;

import it.projectwork.easydoctor.entity.Appointment;
import it.projectwork.easydoctor.constants.AppointmentStatus;
import it.projectwork.easydoctor.entity.UserAccount;
import it.projectwork.easydoctor.dto.ApiMapper;
import it.projectwork.easydoctor.dto.AppointmentResponse;
import it.projectwork.easydoctor.dto.FinancialSummaryResponse;
import it.projectwork.easydoctor.exception.ConflictException;
import it.projectwork.easydoctor.exception.ResourceNotFoundException;
import it.projectwork.easydoctor.repository.AppointmentRepository;
import it.projectwork.easydoctor.repository.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;

import static it.projectwork.easydoctor.util.FinancialSummaryCalculator.calculate;

@Service
public class UserService {
    private final UserAccountRepository accountRepository;
    private final AppointmentRepository appointmentRepository;
    private final AppointmentService appointmentService;
    private final Clock clock;

    public UserService(UserAccountRepository accountRepository, AppointmentRepository appointmentRepository,
                       AppointmentService appointmentService, Clock clock) {
        this.accountRepository = accountRepository;
        this.appointmentRepository = appointmentRepository;
        this.appointmentService = appointmentService;
        this.clock = clock;
    }

    @Transactional
    public List<AppointmentResponse> appointments(String username) {
        appointmentService.cancelExpiredRequests();
        LocalDateTime now = LocalDateTime.now(clock);
        Comparator<Appointment> order = Comparator
                .comparing((Appointment appointment) -> appointment.getSlot().getStartAt().isBefore(now))
                .thenComparing(appointment -> appointment.getSlot().getStartAt(),
                        (first, second) -> first.isBefore(now)
                                ? second.compareTo(first)
                                : first.compareTo(second));
        return appointmentRepository.findDetailedByPatientUsername(account(username).getUsername()).stream()
                .sorted(order)
                .map(ApiMapper::toAppointmentResponse).toList();
    }

    @Transactional
    public FinancialSummaryResponse financialSummary(String username) {
        appointmentService.cancelExpiredRequests();
        return calculate(appointmentRepository.findDetailedByPatientUsername(account(username).getUsername()));
    }

    @Transactional
    public AppointmentResponse cancel(String username, Long id) {
        appointmentService.cancelExpiredRequests();
        Appointment appointment = appointmentRepository.findByIdAndPatientUsernameForUpdate(
                        id, account(username).getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Appuntamento non trovato"));
        if (appointment.getStatus() == AppointmentStatus.CANCELLED
                || appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new ConflictException("L'appuntamento non può essere annullato");
        }
        appointment.cancel("Annullata dall'utente");
        return ApiMapper.toAppointmentResponse(appointment);
    }

    private UserAccount account(String username) {
        return accountRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResourceNotFoundException("Account non trovato"));
    }
}
