package it.projectwork.easydoctor.service;

import it.projectwork.easydoctor.constants.AppointmentStatus;
import it.projectwork.easydoctor.entity.Appointment;
import it.projectwork.easydoctor.entity.Doctor;
import it.projectwork.easydoctor.entity.MedicalCenter;
import it.projectwork.easydoctor.entity.UserAccount;
import it.projectwork.easydoctor.constants.UserRole;
import it.projectwork.easydoctor.dto.AdminSummaryResponse;
import it.projectwork.easydoctor.dto.ApiMapper;
import it.projectwork.easydoctor.dto.AppointmentResponse;
import it.projectwork.easydoctor.dto.CreateDoctorRequest;
import it.projectwork.easydoctor.dto.DoctorAdminResponse;
import it.projectwork.easydoctor.dto.UpdateDoctorRequest;
import it.projectwork.easydoctor.dto.FinancialSummaryResponse;
import it.projectwork.easydoctor.exception.ConflictException;
import it.projectwork.easydoctor.exception.ResourceNotFoundException;
import it.projectwork.easydoctor.repository.AppointmentRepository;
import it.projectwork.easydoctor.repository.DoctorRepository;
import it.projectwork.easydoctor.repository.MedicalCenterRepository;
import it.projectwork.easydoctor.repository.TimeSlotRepository;
import it.projectwork.easydoctor.repository.UserAccountRepository;
import jakarta.persistence.EntityManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static it.projectwork.easydoctor.util.FinancialSummaryCalculator.calculate;

@Service
public class AdminService {
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final MedicalCenterRepository medicalCenterRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final UserAccountRepository accountRepository;
    private final AppointmentService appointmentService;
    private final PasswordEncoder passwordEncoder;
    private final EntityManager entityManager;
    private final Clock clock;

    public AdminService(AppointmentRepository appointmentRepository, DoctorRepository doctorRepository,
                        MedicalCenterRepository medicalCenterRepository, TimeSlotRepository timeSlotRepository,
                        UserAccountRepository accountRepository, AppointmentService appointmentService,
                        PasswordEncoder passwordEncoder, EntityManager entityManager, Clock clock) {
        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.medicalCenterRepository = medicalCenterRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.accountRepository = accountRepository;
        this.appointmentService = appointmentService;
        this.passwordEncoder = passwordEncoder;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    @Transactional
    public List<AppointmentResponse> getAppointments(AppointmentStatus status, Long doctorId, LocalDate date) {
        appointmentService.cancelExpiredRequests();
        List<Appointment> appointments = date == null
                ? appointmentRepository.findDetailed(status, doctorId)
                : appointmentRepository.findDetailedInRange(status, doctorId, date.atStartOfDay(),
                        date.plusDays(1).atStartOfDay());
        return appointments.stream()
                .map(ApiMapper::toAppointmentResponse).toList();
    }

    @Transactional
    public AdminSummaryResponse getSummary() {
        appointmentService.cancelExpiredRequests();
        return new AdminSummaryResponse(appointmentRepository.count(),
                appointmentRepository.countByStatus(AppointmentStatus.REQUESTED),
                appointmentRepository.countByStatus(AppointmentStatus.CONFIRMED),
                appointmentRepository.countByStatus(AppointmentStatus.CANCELLED),
                timeSlotRepository.countByBookedFalseAndStartAtAfter(LocalDateTime.now(clock)));
    }

    @Transactional
    public FinancialSummaryResponse getFinancialSummary() {
        appointmentService.cancelExpiredRequests();
        return calculate(appointmentRepository.findDetailed(null, null));
    }

    @Transactional
    public AppointmentResponse updateStatus(Long id, AppointmentStatus target) {
        appointmentService.cancelExpiredRequests();
        Appointment appointment = appointmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prenotazione non trovata"));
        AppointmentStatus current = appointment.getStatus();
        boolean allowed = current == AppointmentStatus.REQUESTED
                && (target == AppointmentStatus.CONFIRMED || target == AppointmentStatus.CANCELLED)
                || current == AppointmentStatus.CONFIRMED && target == AppointmentStatus.CANCELLED;
        if (!allowed) {
            throw new ConflictException("Transizione di stato non consentita da " + current + " a " + target);
        }
        if (target == AppointmentStatus.CANCELLED) {
            appointment.cancel("Annullata dalla segreteria");
        } else {
            appointment.setStatus(target);
        }
        return ApiMapper.toAppointmentResponse(appointment);
    }

    @Transactional(readOnly = true)
    public List<DoctorAdminResponse> getDoctors() {
        Map<Long, String> usernamesByDoctor = new HashMap<>();
        accountRepository.findAllByDoctorIsNotNull().forEach(account ->
                usernamesByDoctor.put(account.getDoctor().getId(), account.getUsername()));
        return doctorRepository.findAllByOrderByNameAsc().stream()
                .map(doctor -> toAdminResponse(doctor, usernamesByDoctor.getOrDefault(doctor.getId(), "—")))
                .toList();
    }

    @Transactional
    public DoctorAdminResponse createDoctor(CreateDoctorRequest request) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        if (accountRepository.existsByUsernameIgnoreCase(username)) {
            throw new ConflictException("Esiste già un account con questa email");
        }
        MedicalCenter center = resolveCenter(request.medicalCenterId(), request.specialization(), null);
        Doctor doctor = doctorRepository.save(new Doctor(request.name().trim(), request.specialization(),
                request.bio().trim(), center, request.consultationFee(), true));
        entityManager.persist(new UserAccount(username, passwordEncoder.encode(request.password()), UserRole.DOCTOR,
                doctor.getName(), username, null, doctor, true));
        return toAdminResponse(doctor, username);
    }

    @Transactional
    public DoctorAdminResponse updateDoctor(Long id, UpdateDoctorRequest request) {
        Doctor doctor = doctorRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Medico non trovato"));
        doctor.setName(request.name().trim());
        doctor.setSpecialty(request.specialization());
        doctor.setBio(request.bio().trim());
        doctor.setConsultationFee(request.consultationFee());
        doctor.setMedicalCenter(resolveCenter(request.medicalCenterId(), request.specialization(), doctor));
        String username = accountRepository.findByDoctorId(id).map(account -> {
            account.setDisplayName(doctor.getName());
            return account.getUsername();
        }).orElse("—");
        return toAdminResponse(doctor, username);
    }

    @Transactional
    public DoctorAdminResponse setDoctorActive(Long id, boolean active) {
        Doctor doctor = doctorRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Medico non trovato"));
        doctor.setActive(active);
        String username = accountRepository.findByDoctorId(id).map(account -> {
            account.setActive(active);
            return account.getUsername();
        }).orElse("—");
        return toAdminResponse(doctor, username);
    }

    private DoctorAdminResponse toAdminResponse(Doctor doctor, String username) {
        return new DoctorAdminResponse(doctor.getId(), doctor.getName(), username,
                doctor.getSpecialty().name(), doctor.getSpecialty().getLabel(), doctor.getBio(),
                doctor.getConsultationFee(), doctor.isActive(),
                ApiMapper.toMedicalCenterResponse(doctor.getMedicalCenter()));
    }

    private MedicalCenter resolveCenter(Long centerId, it.projectwork.easydoctor.constants.MedicalSpecialization specialty,
                                        Doctor currentDoctor) {
        if (centerId != null) {
            return medicalCenterRepository.findDetailedById(centerId)
                    .filter(center -> center.isActive() && center.offers(specialty))
                    .orElseThrow(() -> new ConflictException(
                            "Il centro selezionato non offre questa specializzazione"));
        }
        if (currentDoctor != null && currentDoctor.getMedicalCenter() != null
                && currentDoctor.getMedicalCenter().offers(specialty)) {
            return currentDoctor.getMedicalCenter();
        }
        return medicalCenterRepository.findActiveBySpecialization(specialty).stream().findFirst()
                .orElseThrow(() -> new ConflictException(
                        "Nessun centro medico offre questa specializzazione"));
    }
}
