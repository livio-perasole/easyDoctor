package it.projectwork.easydoctor.repository;

import it.projectwork.easydoctor.entity.Doctor;
import it.projectwork.easydoctor.constants.MedicalSpecialization;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    List<Doctor> findByActiveTrueOrderByNameAsc();

    List<Doctor> findByActiveTrueAndSpecialtyOrderByNameAsc(MedicalSpecialization specialty);

    List<Doctor> findByActiveTrueAndMedicalCenterIdOrderByNameAsc(Long medicalCenterId);

    List<Doctor> findByActiveTrueAndMedicalCenterIdAndSpecialtyOrderByNameAsc(
            Long medicalCenterId, MedicalSpecialization specialty);

    List<Doctor> findAllByOrderByNameAsc();

    Optional<Doctor> findByNameIgnoreCase(String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Doctor d where d.id = :id")
    Optional<Doctor> findByIdForUpdate(@Param("id") Long id);
}
