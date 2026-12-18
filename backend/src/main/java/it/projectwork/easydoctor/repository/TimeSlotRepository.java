package it.projectwork.easydoctor.repository;

import it.projectwork.easydoctor.entity.TimeSlot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TimeSlotRepository extends JpaRepository<TimeSlot, Long> {

    @Query("""
            select s from TimeSlot s
            join fetch s.doctor d
            where d.id = :doctorId
              and d.active = true
              and s.booked = false
              and s.startAt >= :from
              and s.startAt < :to
            order by s.startAt
            """)
    List<TimeSlot> findAvailableForDoctorAndRange(@Param("doctorId") Long doctorId,
                                                   @Param("from") LocalDateTime from,
                                                   @Param("to") LocalDateTime to);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from TimeSlot s join fetch s.doctor where s.id = :id")
    Optional<TimeSlot> findByIdForUpdate(@Param("id") Long id);

    boolean existsByDoctorIdAndStartAt(Long doctorId, LocalDateTime startAt);

    List<TimeSlot> findAllByStartAtAfter(LocalDateTime from);

    @Query("""
            select count(s) from TimeSlot s
            where s.doctor.id = :doctorId
              and s.startAt < :endAt
              and s.endAt > :startAt
            """)
    long countOverlapping(@Param("doctorId") Long doctorId,
                          @Param("startAt") LocalDateTime startAt,
                          @Param("endAt") LocalDateTime endAt);

    @Query("""
            select s from TimeSlot s join fetch s.doctor d
            where d.id = :doctorId and s.startAt >= :from
            order by s.startAt
            """)
    List<TimeSlot> findFutureByDoctor(@Param("doctorId") Long doctorId,
                                      @Param("from") LocalDateTime from);

    long countByBookedFalseAndStartAtAfter(LocalDateTime now);
}
