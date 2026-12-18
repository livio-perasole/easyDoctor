package it.projectwork.easydoctor.repository;

import it.projectwork.easydoctor.entity.MedicalReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MedicalReportRepository extends JpaRepository<MedicalReport, Long> {

    @Query("""
            select r from MedicalReport r
            join fetch r.appointment a
            join fetch a.slot s
            join fetch s.doctor d
            where r.id = :id and d.id = :doctorId
            """)
    Optional<MedicalReport> findByIdAndDoctorId(@Param("id") Long id, @Param("doctorId") Long doctorId);

    @Query("""
            select r from MedicalReport r
            join fetch r.appointment a
            join fetch a.slot s
            join fetch s.doctor
            where r.id = :id and lower(a.patientAccount.username) = lower(:username)
            """)
    Optional<MedicalReport> findByIdAndPatientUsername(@Param("id") Long id,
                                                        @Param("username") String username);

    @Query("""
            select r from MedicalReport r
            join fetch r.appointment a
            join fetch a.slot s
            join fetch s.doctor
            where r.id = :id
            """)
    Optional<MedicalReport> findDetailedById(@Param("id") Long id);
}
