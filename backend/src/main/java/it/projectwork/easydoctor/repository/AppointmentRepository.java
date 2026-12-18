package it.projectwork.easydoctor.repository;

import it.projectwork.easydoctor.entity.Appointment;
import it.projectwork.easydoctor.constants.AppointmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Query("""
            select a from Appointment a
            join fetch a.slot s
            join fetch s.doctor
            where upper(a.bookingCode) = upper(:bookingCode)
              and lower(a.patientEmail) = lower(:email)
            """)
    Optional<Appointment> findForLookup(@Param("bookingCode") String bookingCode, @Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select a from Appointment a
            join fetch a.slot s
            join fetch s.doctor
            where upper(a.bookingCode) = upper(:bookingCode)
              and lower(a.patientEmail) = lower(:email)
            """)
    Optional<Appointment> findForCancellation(@Param("bookingCode") String bookingCode, @Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appointment a join fetch a.slot s join fetch s.doctor where a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select a from Appointment a
            join fetch a.slot s
            where a.status = :status and s.endAt <= :now
            """)
    List<Appointment> findExpiredByStatusForUpdate(@Param("status") AppointmentStatus status,
                                                    @Param("now") LocalDateTime now);

    @Query("""
            select distinct a from Appointment a
            join fetch a.slot s join fetch s.doctor d
            left join fetch a.reports
            where (:status is null or a.status = :status)
              and (:doctorId is null or d.id = :doctorId)
            order by a.createdAt desc
            """)
    List<Appointment> findDetailed(@Param("status") AppointmentStatus status,
                                   @Param("doctorId") Long doctorId);

    @Query("""
            select distinct a from Appointment a
            join fetch a.slot s join fetch s.doctor d
            left join fetch a.reports
            where (:status is null or a.status = :status)
              and (:doctorId is null or d.id = :doctorId)
              and s.startAt >= :from and s.startAt < :to
            order by a.createdAt desc
            """)
    List<Appointment> findDetailedInRange(@Param("status") AppointmentStatus status,
                                          @Param("doctorId") Long doctorId,
                                          @Param("from") LocalDateTime from,
                                          @Param("to") LocalDateTime to);

    @Query("""
            select distinct a from Appointment a join fetch a.slot s join fetch s.doctor
            left join fetch a.reports
            where lower(a.patientAccount.username) = lower(:username)
            order by s.startAt desc
            """)
    List<Appointment> findDetailedByPatientUsername(@Param("username") String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select a from Appointment a join fetch a.slot s join fetch s.doctor d
            where a.id = :id and d.id = :doctorId
            """)
    Optional<Appointment> findByIdAndDoctorIdForUpdate(@Param("id") Long id, @Param("doctorId") Long doctorId);

    @Query("""
            select a from Appointment a join fetch a.slot s join fetch s.doctor d
            where a.id = :id and d.id = :doctorId
            """)
    Optional<Appointment> findDetailedByIdAndDoctorId(@Param("id") Long id, @Param("doctorId") Long doctorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select a from Appointment a join fetch a.slot s join fetch s.doctor
            where a.id = :id and lower(a.patientAccount.username) = lower(:username)
            """)
    Optional<Appointment> findByIdAndPatientUsernameForUpdate(@Param("id") Long id,
                                                               @Param("username") String username);

    List<Appointment> findAllByPatientAccountIsNull();

    boolean existsByBookingCode(String bookingCode);

    boolean existsBySlotId(Long slotId);

    long countByStatus(AppointmentStatus status);

}
