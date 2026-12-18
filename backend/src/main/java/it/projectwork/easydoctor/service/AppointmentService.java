package it.projectwork.easydoctor.service;

import it.projectwork.easydoctor.entity.Appointment;
import it.projectwork.easydoctor.constants.AppointmentStatus;
import it.projectwork.easydoctor.entity.TimeSlot;
import it.projectwork.easydoctor.entity.UserAccount;
import it.projectwork.easydoctor.dto.ApiMapper;
import it.projectwork.easydoctor.dto.AppointmentResponse;
import it.projectwork.easydoctor.dto.BookingLookupRequest;
import it.projectwork.easydoctor.dto.CreateAppointmentRequest;
import it.projectwork.easydoctor.exception.BadRequestException;
import it.projectwork.easydoctor.exception.ConflictException;
import it.projectwork.easydoctor.exception.ResourceNotFoundException;
import it.projectwork.easydoctor.repository.AppointmentRepository;
import it.projectwork.easydoctor.repository.TimeSlotRepository;
import it.projectwork.easydoctor.repository.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AppointmentService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("(?=.*\\d)[0-9+()\\s.-]{5,40}");

    private final AppointmentRepository appointmentRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final UserAccountRepository accountRepository;
    private final Clock clock;

    public AppointmentService(AppointmentRepository appointmentRepository,
                              TimeSlotRepository timeSlotRepository, UserAccountRepository accountRepository,
                              Clock clock) {
        this.appointmentRepository = appointmentRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.accountRepository = accountRepository;
        this.clock = clock;
    }

    @Transactional
    public AppointmentResponse create(String username, CreateAppointmentRequest request) {
        UserAccount account = accountRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResourceNotFoundException("Account non trovato"));
        String patientPhone = normalizePhone(request.patientPhone());
        TimeSlot slot = timeSlotRepository.findByIdForUpdate(request.slotId())
                .orElseThrow(() -> new ResourceNotFoundException("Slot non trovato"));
        if (!slot.getDoctor().isActive()) {
            throw new ConflictException("Il medico non è attualmente disponibile");
        }
        if (slot.isBooked()) {
            throw new ConflictException("Lo slot è già stato prenotato");
        }
        if (!slot.getStartAt().isAfter(LocalDateTime.now(clock))) {
            throw new ConflictException("Non è possibile prenotare uno slot già iniziato");
        }

        slot.setBooked(true);
        Appointment appointment = new Appointment(
                generateBookingCode(),
                slot,
                account,
                request.patientName().trim(),
                request.patientEmail().trim().toLowerCase(Locale.ROOT),
                patientPhone,
                normalizeNotes(request.notes()),
                slot.getDoctor().getConsultationFee(),
                AppointmentStatus.REQUESTED,
                LocalDateTime.now(clock)
        );
        return ApiMapper.toPublicAppointmentResponse(appointmentRepository.saveAndFlush(appointment));
    }

    @Transactional
    public AppointmentResponse lookup(BookingLookupRequest request) {
        cancelExpiredRequests();
        Appointment appointment = appointmentRepository.findForLookup(
                        request.bookingCode().trim(), request.email().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Prenotazione non trovata"));
        return ApiMapper.toPublicAppointmentResponse(appointment);
    }

    @Transactional
    public AppointmentResponse cancel(BookingLookupRequest request) {
        cancelExpiredRequests();
        Appointment appointment = appointmentRepository.findForCancellation(
                        request.bookingCode().trim(), request.email().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Prenotazione non trovata"));
        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw new ConflictException("La prenotazione è già stata annullata");
        }
        appointment.cancel("Annullata dall'utente");
        return ApiMapper.toPublicAppointmentResponse(appointment);
    }

    @Transactional
    public void cancelExpiredRequests() {
        appointmentRepository.findExpiredByStatusForUpdate(
                        AppointmentStatus.REQUESTED, LocalDateTime.now(clock))
                .forEach(appointment -> appointment.cancel(
                        "Annullata automaticamente: data e ora dell'appuntamento trascorse"));
    }

    private String generateBookingCode() {
        String bookingCode;
        do {
            bookingCode = "ED-" + UUID.randomUUID().toString()
                    .replace("-", "")
                    .substring(0, 10)
                    .toUpperCase(Locale.ROOT);
        } while (appointmentRepository.existsByBookingCode(bookingCode));
        return bookingCode;
    }

    private String normalizeNotes(String notes) {
        if (notes == null || notes.isBlank()) {
            return null;
        }
        return notes.trim();
    }

    private String normalizePhone(String phone) {
        String normalized = phone.trim();
        if (!PHONE_PATTERN.matcher(normalized).matches()) {
            throw new BadRequestException("Il telefono deve contenere da 5 a 40 caratteri validi");
        }
        return normalized;
    }
}
