package it.projectwork.easydoctor.service;

import it.projectwork.easydoctor.entity.Doctor;
import it.projectwork.easydoctor.constants.MedicalSpecialization;
import it.projectwork.easydoctor.dto.ApiMapper;
import it.projectwork.easydoctor.dto.DoctorResponse;
import it.projectwork.easydoctor.dto.MedicalCenterResponse;
import it.projectwork.easydoctor.dto.SlotResponse;
import it.projectwork.easydoctor.dto.SpecializationResponse;
import it.projectwork.easydoctor.exception.ResourceNotFoundException;
import it.projectwork.easydoctor.repository.DoctorRepository;
import it.projectwork.easydoctor.repository.MedicalCenterRepository;
import it.projectwork.easydoctor.repository.TimeSlotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

@Service
public class CatalogService {

    private final DoctorRepository doctorRepository;
    private final MedicalCenterRepository medicalCenterRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final Clock clock;

    public CatalogService(DoctorRepository doctorRepository, MedicalCenterRepository medicalCenterRepository,
                          TimeSlotRepository timeSlotRepository, Clock clock) {
        this.doctorRepository = doctorRepository;
        this.medicalCenterRepository = medicalCenterRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<DoctorResponse> getActiveDoctors(MedicalSpecialization specialization, Long medicalCenterId) {
        List<Doctor> doctors;
        if (medicalCenterId != null && specialization != null) {
            medicalCenterRepository.findDetailedById(medicalCenterId)
                    .filter(center -> center.isActive() && center.offers(specialization))
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Centro medico non trovato per la specializzazione selezionata"));
            doctors = doctorRepository.findByActiveTrueAndMedicalCenterIdAndSpecialtyOrderByNameAsc(
                    medicalCenterId, specialization);
        } else if (medicalCenterId != null) {
            doctors = doctorRepository.findByActiveTrueAndMedicalCenterIdOrderByNameAsc(medicalCenterId);
        } else if (specialization != null) {
            doctors = doctorRepository.findByActiveTrueAndSpecialtyOrderByNameAsc(specialization);
        } else {
            doctors = doctorRepository.findByActiveTrueOrderByNameAsc();
        }
        return doctors.stream()
                .filter(doctor -> doctor.getMedicalCenter() != null && doctor.getMedicalCenter().isActive())
                .map(ApiMapper::toDoctorResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MedicalCenterResponse> getActiveMedicalCenters(MedicalSpecialization specialization) {
        return (specialization == null
                ? medicalCenterRepository.findActiveDetailed()
                : medicalCenterRepository.findActiveBySpecialization(specialization)).stream()
                .map(ApiMapper::toMedicalCenterResponse)
                .toList();
    }

    public List<SpecializationResponse> getSpecializations() {
        return Stream.of(MedicalSpecialization.values())
                .map(value -> new SpecializationResponse(value.name(), value.getLabel()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SlotResponse> getAvailableSlots(Long doctorId, LocalDate date) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .filter(value -> value.isActive() && value.getMedicalCenter() != null
                        && value.getMedicalCenter().isActive())
                .orElseThrow(() -> new ResourceNotFoundException("Medico non trovato o non disponibile"));
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime from = date.atStartOfDay();
        if (date.equals(LocalDate.now(clock)) && now.isAfter(from)) {
            from = now;
        }
        if (date.isBefore(LocalDate.now(clock))) {
            return List.of();
        }
        return timeSlotRepository.findAvailableForDoctorAndRange(doctor.getId(), from, date.plusDays(1).atStartOfDay())
                .stream()
                .map(ApiMapper::toSlotResponse)
                .toList();
    }
}
