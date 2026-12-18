package it.projectwork.easydoctor.service;

import it.projectwork.easydoctor.entity.Appointment;
import it.projectwork.easydoctor.constants.AppointmentStatus;
import it.projectwork.easydoctor.entity.Doctor;
import it.projectwork.easydoctor.entity.TimeSlot;
import it.projectwork.easydoctor.entity.UserAccount;
import it.projectwork.easydoctor.dto.ApiMapper;
import it.projectwork.easydoctor.dto.AppointmentActionRequest;
import it.projectwork.easydoctor.dto.AppointmentResponse;
import it.projectwork.easydoctor.dto.AvailabilityRequest;
import it.projectwork.easydoctor.dto.SlotResponse;
import it.projectwork.easydoctor.dto.FinancialSummaryResponse;
import it.projectwork.easydoctor.exception.BadRequestException;
import it.projectwork.easydoctor.exception.ConflictException;
import it.projectwork.easydoctor.exception.ResourceNotFoundException;
import it.projectwork.easydoctor.repository.AppointmentRepository;
import it.projectwork.easydoctor.repository.DoctorRepository;
import it.projectwork.easydoctor.repository.TimeSlotRepository;
import it.projectwork.easydoctor.repository.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import static it.projectwork.easydoctor.util.FinancialSummaryCalculator.calculate;

@Service
public class DoctorService {
    private final UserAccountRepository accountRepository;
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final AppointmentService appointmentService;
    private final CancellationEmailService emailService;
    private final Clock clock;

    public DoctorService(UserAccountRepository accountRepository, DoctorRepository doctorRepository,
                         AppointmentRepository appointmentRepository, TimeSlotRepository timeSlotRepository,
                         AppointmentService appointmentService, CancellationEmailService emailService, Clock clock) {
        this.accountRepository = accountRepository;
        this.doctorRepository = doctorRepository;
        this.appointmentRepository = appointmentRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.appointmentService = appointmentService;
        this.emailService = emailService;
        this.clock = clock;
    }

    @Transactional
    public List<AppointmentResponse> appointments(String username, LocalDate date, AppointmentStatus status) {
        appointmentService.cancelExpiredRequests();
        Long doctorId = currentDoctor(username).getId();
        List<Appointment> appointments = date == null
                ? appointmentRepository.findDetailed(status, doctorId)
                : appointmentRepository.findDetailedInRange(status, doctorId, date.atStartOfDay(),
                        date.plusDays(1).atStartOfDay());
        return appointments.stream()
                .sorted(Comparator.comparing((Appointment appointment) -> appointment.getSlot().getStartAt())
                        .reversed())
                .map(ApiMapper::toAppointmentResponse).toList();
    }

    @Transactional
    public FinancialSummaryResponse financialSummary(String username) {
        appointmentService.cancelExpiredRequests();
        return calculate(appointmentRepository.findDetailed(null, currentDoctor(username).getId()));
    }

    @Transactional(readOnly = true)
    public List<SlotResponse> availability(String username) {
        Long doctorId = currentDoctor(username).getId();
        return timeSlotRepository.findFutureByDoctor(doctorId, LocalDateTime.now(clock)).stream()
                .map(ApiMapper::toSlotResponse).toList();
    }

    @Transactional
    public SlotResponse addAvailability(String username, AvailabilityRequest request) {
        Doctor current = currentDoctor(username);
        Doctor doctor = doctorRepository.findByIdForUpdate(current.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Medico non trovato"));
        LocalDateTime startAt = request.date().atTime(request.startTime());
        LocalDateTime endAt = request.date().atTime(request.endTime());
        if (!startAt.isAfter(LocalDateTime.now(clock))) {
            throw new BadRequestException("La disponibilità deve essere futura");
        }
        if (!Duration.between(startAt, endAt).equals(TimeSlot.VISIT_DURATION)) {
            throw new BadRequestException("La visita deve durare 60 minuti");
        }
        if (timeSlotRepository.countOverlapping(doctor.getId(), startAt, endAt) > 0) {
            throw new ConflictException("La fascia si sovrappone a una disponibilità esistente");
        }
        return ApiMapper.toSlotResponse(timeSlotRepository.save(new TimeSlot(doctor, startAt, endAt, false)));
    }

    @Transactional
    public void removeAvailability(String username, Long slotId) {
        Long doctorId = currentDoctor(username).getId();
        TimeSlot slot = timeSlotRepository.findByIdForUpdate(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Disponibilità non trovata"));
        if (!slot.getDoctor().getId().equals(doctorId)) {
            throw new ResourceNotFoundException("Disponibilità non trovata");
        }
        if (slot.isBooked()) {
            throw new ConflictException("Non puoi eliminare una fascia già prenotata");
        }
        if (appointmentRepository.existsBySlotId(slotId)) {
            throw new ConflictException("Non puoi eliminare una fascia collegata allo storico appuntamenti");
        }
        if (!slot.getStartAt().isAfter(LocalDateTime.now(clock))) {
            throw new ConflictException("Non puoi eliminare una fascia già iniziata");
        }
        timeSlotRepository.delete(slot);
    }

    @Transactional
    public AppointmentResponse updateAppointment(String username, Long appointmentId,
                                                  AppointmentActionRequest request) {
        appointmentService.cancelExpiredRequests();
        Long doctorId = currentDoctor(username).getId();
        Appointment appointment = appointmentRepository.findByIdAndDoctorIdForUpdate(appointmentId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Appuntamento non trovato"));
        AppointmentStatus target = request.status();
        if (!allowed(appointment.getStatus(), target)) {
            throw new ConflictException("Transizione di stato non consentita");
        }
        if (target == AppointmentStatus.CANCELLED) {
            String reason = request.reason() == null ? "" : request.reason().trim();
            if (reason.length() < 3) {
                throw new BadRequestException("Inserisci una breve motivazione della cancellazione");
            }
            appointment.cancel(reason);
        } else {
            appointment.setStatus(target);
        }
        AppointmentResponse response = ApiMapper.toAppointmentResponse(appointment);
        if (target == AppointmentStatus.CANCELLED) {
            emailService.sendDoctorCancellation(appointment);
        }
        return response;
    }

    private Doctor currentDoctor(String username) {
        UserAccount account = accountRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResourceNotFoundException("Account non trovato"));
        if (account.getDoctor() == null) {
            throw new ResourceNotFoundException("Profilo medico non trovato");
        }
        return account.getDoctor();
    }

    private boolean allowed(AppointmentStatus current, AppointmentStatus target) {
        return current == AppointmentStatus.REQUESTED
                && (target == AppointmentStatus.CONFIRMED || target == AppointmentStatus.CANCELLED)
                || current == AppointmentStatus.CONFIRMED
                && (target == AppointmentStatus.CANCELLED || target == AppointmentStatus.COMPLETED);
    }
}
