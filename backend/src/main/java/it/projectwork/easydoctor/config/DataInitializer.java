package it.projectwork.easydoctor.config;

import it.projectwork.easydoctor.entity.Doctor;
import it.projectwork.easydoctor.entity.MedicalCenter;
import it.projectwork.easydoctor.constants.MedicalSpecialization;
import it.projectwork.easydoctor.entity.TimeSlot;
import it.projectwork.easydoctor.entity.UserAccount;
import it.projectwork.easydoctor.constants.UserRole;
import it.projectwork.easydoctor.repository.DoctorRepository;
import it.projectwork.easydoctor.repository.AppointmentRepository;
import it.projectwork.easydoctor.repository.MedicalCenterRepository;
import it.projectwork.easydoctor.repository.TimeSlotRepository;
import it.projectwork.easydoctor.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.math.BigDecimal;

@Component
public class DataInitializer implements ApplicationRunner {

    private final UserAccountRepository accountRepository;
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final MedicalCenterRepository medicalCenterRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final String adminUsername;
    private final String adminPassword;
    private final String doctorPassword;
    private final String userPassword;

    public DataInitializer(UserAccountRepository accountRepository, DoctorRepository doctorRepository,
                           AppointmentRepository appointmentRepository,
                           MedicalCenterRepository medicalCenterRepository,
                           TimeSlotRepository timeSlotRepository, PasswordEncoder passwordEncoder, Clock clock,
                           @Value("${app.admin.username}") String adminUsername,
                           @Value("${app.admin.password}") String adminPassword,
                           @Value("${app.seed.doctor-password}") String doctorPassword,
                           @Value("${app.seed.user-password}") String userPassword) {
        this.accountRepository = accountRepository;
        this.doctorRepository = doctorRepository;
        this.appointmentRepository = appointmentRepository;
        this.medicalCenterRepository = medicalCenterRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
        this.doctorPassword = doctorPassword;
        this.userPassword = userPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        validatePassword(adminPassword);
        validatePassword(doctorPassword);
        validatePassword(userPassword);
        upsertAccount(adminUsername, adminPassword, UserRole.ADMIN, "Amministrazione Easy Doctor",
                "admin@easydoctor.it", null, null);

        MedicalCenter centroNapoli = upsertCenter("Easy Doctor Napoli Centro", "Via delle Magnolie 18, Napoli",
                "081 555 0180", 40.8518, 14.2681, Set.of(MedicalSpecialization.CARDIOLOGY,
                         MedicalSpecialization.DERMATOLOGY, MedicalSpecialization.RADIOLOGY));
        MedicalCenter centroVomero = upsertCenter("Easy Doctor Vomero", "Corso Europa 42, Napoli",
                "081 555 0240", 40.8453, 14.2334, Set.of(MedicalSpecialization.ORTHOPEDICS,
                         MedicalSpecialization.NEUROLOGY));

        List<DoctorSeed> seeds = List.of(
                new DoctorSeed("Dott.ssa Giulia Bianchi", "giulia.bianchi@easydoctor.it",
                        MedicalSpecialization.CARDIOLOGY,
                        "Specialista in cardiologia clinica e prevenzione cardiovascolare.",
                        new BigDecimal("120.00"), centroNapoli),
                new DoctorSeed("Dott. Marco Rossi", "marco.rossi@easydoctor.it",
                        MedicalSpecialization.DERMATOLOGY,
                        "Dermatologo esperto nella diagnosi delle principali patologie della pelle.",
                        new BigDecimal("90.00"), centroNapoli),
                new DoctorSeed("Dott.ssa Elena Conti", "elena.conti@easydoctor.it",
                        MedicalSpecialization.ORTHOPEDICS,
                        "Specialista in ortopedia e recupero delle patologie muscolo-scheletriche.",
                        new BigDecimal("100.00"), centroVomero)
        );

        List<Doctor> doctors = new ArrayList<>();
        for (DoctorSeed seed : seeds) {
            Doctor doctor = doctorRepository.findByNameIgnoreCase(seed.name())
                    .orElseGet(() -> new Doctor(seed.name(), seed.specialization(), seed.bio(), seed.medicalCenter(),
                            seed.consultationFee(), true));
            doctor.setName(seed.name());
            doctor.setSpecialty(seed.specialization());
            doctor.setBio(seed.bio());
            doctor.setMedicalCenter(seed.medicalCenter());
            doctor.setConsultationFee(seed.consultationFee());
            Doctor saved = doctorRepository.save(doctor);
            doctors.add(saved);
            upsertAccount(seed.username(), doctorPassword, UserRole.DOCTOR, seed.name(), seed.username(),
                    null, saved);
        }

        UserAccount demoPatient = upsertAccount("paziente@easydoctor.it", userPassword, UserRole.USER, "Mario Esposito",
                "paziente@easydoctor.it", "+39 333 0000000", null);
        linkLegacyAppointmentsToPatientAccount(demoPatient);
        assignLegacyDoctorsToCompatibleCenter(centroNapoli, centroVomero);
        assignLegacyAppointmentCosts();
        alignFutureSlotsWithVisitDuration();
        seedAvailability(doctors);
    }

    private MedicalCenter upsertCenter(String name, String address, String phone, Double latitude, Double longitude,
                                       Set<MedicalSpecialization> specializations) {
        MedicalCenter center = medicalCenterRepository.findByNameIgnoreCase(name)
                .orElseGet(() -> new MedicalCenter(name, address, phone, latitude, longitude, specializations, true));
        center.setName(name);
        center.setAddress(address);
        center.setPhone(phone);
        center.setLatitude(latitude);
        center.setLongitude(longitude);
        center.setSpecializations(specializations);
        center.setActive(true);
        return medicalCenterRepository.save(center);
    }

    private void assignLegacyDoctorsToCompatibleCenter(MedicalCenter primary, MedicalCenter secondary) {
        doctorRepository.findAll().forEach(doctor -> {
            if (doctor.getMedicalCenter() == null) {
                doctor.setMedicalCenter(secondary.offers(doctor.getSpecialty()) ? secondary : primary);
            }
            if (doctor.getConsultationFee() == null) {
                doctor.setConsultationFee(new BigDecimal("80.00"));
            }
        });
    }

    private UserAccount upsertAccount(String username, String password, UserRole role, String displayName,
                               String email, String phone, Doctor doctor) {
        UserAccount account = accountRepository.findByUsernameIgnoreCase(username)
                .orElseGet(() -> new UserAccount(username.toLowerCase(), passwordEncoder.encode(password), role,
                        displayName, email.toLowerCase(), phone, doctor, true));
        if (!passwordEncoder.matches(password, account.getPasswordHash())) {
            account.updatePasswordHash(passwordEncoder.encode(password));
        }
        account.setDisplayName(displayName);
        account.setEmail(email.toLowerCase());
        account.setPhone(phone);
        account.setActive(doctor == null || doctor.isActive());
        return accountRepository.save(account);
    }

    private void seedAvailability(List<Doctor> doctors) {
        LocalDate today = LocalDate.now(clock);
        List<LocalTime> times = List.of(LocalTime.of(9, 0), LocalTime.of(11, 0), LocalTime.of(15, 0));
        for (int offset = 1; offset <= 14; offset++) {
            LocalDate date = today.plusDays(offset);
            if (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }
            for (Doctor doctor : doctors) {
                for (LocalTime time : times) {
                    LocalDateTime startAt = date.atTime(time);
                    if (!timeSlotRepository.existsByDoctorIdAndStartAt(doctor.getId(), startAt)) {
                        timeSlotRepository.save(new TimeSlot(doctor, startAt,
                                startAt.plus(TimeSlot.VISIT_DURATION), false));
                    }
                }
            }
        }
    }

    private void alignFutureSlotsWithVisitDuration() {
        timeSlotRepository.findAllByStartAtAfter(LocalDateTime.now(clock)).stream()
                .filter(slot -> !java.time.Duration.between(slot.getStartAt(), slot.getEndAt())
                        .equals(TimeSlot.VISIT_DURATION))
                .forEach(TimeSlot::applyVisitDuration);
    }

    private void linkLegacyAppointmentsToPatientAccount(UserAccount patient) {
        appointmentRepository.findAllByPatientAccountIsNull().stream()
                .filter(appointment -> patient.getEmail().equalsIgnoreCase(appointment.getPatientEmail()))
                .forEach(appointment -> appointment.setPatientAccount(patient));
    }

    private void assignLegacyAppointmentCosts() {
        appointmentRepository.findAll().stream()
                .filter(appointment -> appointment.getCost() == null)
                .forEach(appointment -> appointment.setCost(appointment.getSlot().getDoctor().getConsultationFee()));
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 8) {
            throw new IllegalStateException("Le password iniziali devono contenere almeno 8 caratteri");
        }
    }

    private record DoctorSeed(String name, String username, MedicalSpecialization specialization, String bio,
                              BigDecimal consultationFee,
                              MedicalCenter medicalCenter) {
    }
}
