package it.projectwork.easydoctor.service;

import it.projectwork.easydoctor.constants.AppointmentStatus;
import it.projectwork.easydoctor.dto.ApiMapper;
import it.projectwork.easydoctor.dto.MedicalReportResponse;
import it.projectwork.easydoctor.dto.StoredReportFile;
import it.projectwork.easydoctor.entity.Appointment;
import it.projectwork.easydoctor.entity.MedicalReport;
import it.projectwork.easydoctor.entity.UserAccount;
import it.projectwork.easydoctor.exception.BadRequestException;
import it.projectwork.easydoctor.exception.ConflictException;
import it.projectwork.easydoctor.exception.ResourceNotFoundException;
import it.projectwork.easydoctor.repository.AppointmentRepository;
import it.projectwork.easydoctor.repository.MedicalReportRepository;
import it.projectwork.easydoctor.repository.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class ReportService {

    private static final int MAX_FILES_PER_UPLOAD = 5;

    private final UserAccountRepository accountRepository;
    private final AppointmentRepository appointmentRepository;
    private final MedicalReportRepository reportRepository;
    private final ReportStorageService storageService;
    private final Clock clock;

    public ReportService(UserAccountRepository accountRepository, AppointmentRepository appointmentRepository,
                         MedicalReportRepository reportRepository, ReportStorageService storageService, Clock clock) {
        this.accountRepository = accountRepository;
        this.appointmentRepository = appointmentRepository;
        this.reportRepository = reportRepository;
        this.storageService = storageService;
        this.clock = clock;
    }

    @Transactional
    public List<MedicalReportResponse> upload(String username, Long appointmentId, List<MultipartFile> files) {
        if (files == null || files.isEmpty() || files.size() > MAX_FILES_PER_UPLOAD) {
            throw new BadRequestException("Carica da uno a cinque file per volta");
        }
        Long doctorId = doctorId(account(username));
        Appointment appointment = appointmentRepository.findDetailedByIdAndDoctorId(appointmentId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Appuntamento non trovato"));
        if (appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new ConflictException("Puoi caricare referti solo per visite completate");
        }
        storageService.validateAll(files);
        List<ReportStorageService.StoredUpload> storedFiles = new ArrayList<>();
        try {
            for (MultipartFile file : files) {
                storedFiles.add(storageService.store(file));
            }
            LocalDateTime uploadedAt = LocalDateTime.now(clock);
            return storedFiles.stream()
                    .map(stored -> reportRepository.save(new MedicalReport(appointment,
                            stored.originalFilename(), stored.storedFilename(), stored.contentType(), stored.size(),
                            uploadedAt)))
                    .map(ApiMapper::toMedicalReportResponse)
                    .toList();
        } catch (RuntimeException exception) {
            storedFiles.forEach(stored -> {
                try { storageService.delete(stored.storedFilename()); } catch (RuntimeException ignored) { }
            });
            throw exception;
        }
    }

    @Transactional
    public void delete(String username, Long reportId) {
        MedicalReport report = reportRepository.findByIdAndDoctorId(reportId, doctorId(account(username)))
                .orElseThrow(() -> new ResourceNotFoundException("Referto non trovato"));
        storageService.delete(report.getStoredFilename());
        reportRepository.delete(report);
    }

    @Transactional(readOnly = true)
    public StoredReportFile download(String username, Long reportId) {
        UserAccount account = account(username);
        MedicalReport report = (switch (account.getRole()) {
            case DOCTOR -> reportRepository.findByIdAndDoctorId(reportId, doctorId(account));
            case USER -> reportRepository.findByIdAndPatientUsername(reportId, account.getUsername());
            case ADMIN -> reportRepository.findDetailedById(reportId);
        })
                .orElseThrow(() -> new ResourceNotFoundException("Referto non trovato"));
        return storedFile(report);
    }

    private StoredReportFile storedFile(MedicalReport report) {
        return new StoredReportFile(storageService.load(report.getStoredFilename()), report.getOriginalFilename(),
                report.getContentType(), report.getFileSize());
    }

    private Long doctorId(UserAccount account) {
        if (account.getDoctor() == null) {
            throw new ResourceNotFoundException("Profilo medico non trovato");
        }
        return account.getDoctor().getId();
    }

    private UserAccount account(String username) {
        return accountRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResourceNotFoundException("Account non trovato"));
    }
}
