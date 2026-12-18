package it.projectwork.easydoctor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Duration;
import java.time.LocalDateTime;

@Entity
@Table(name = "time_slots", uniqueConstraints = {
        @UniqueConstraint(name = "uk_slot_doctor_start", columnNames = {"doctor_id", "start_at"})
})
public class TimeSlot {

    public static final Duration VISIT_DURATION = Duration.ofMinutes(60);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    @Column(name = "end_at", nullable = false)
    private LocalDateTime endAt;

    @Column(nullable = false)
    private boolean booked;

    protected TimeSlot() {
    }

    public TimeSlot(Doctor doctor, LocalDateTime startAt, LocalDateTime endAt, boolean booked) {
        this.doctor = doctor;
        this.startAt = startAt;
        this.endAt = endAt;
        this.booked = booked;
    }

    public Long getId() {
        return id;
    }

    public Doctor getDoctor() {
        return doctor;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public LocalDateTime getEndAt() {
        return endAt;
    }

    public boolean isBooked() {
        return booked;
    }

    public void applyVisitDuration() {
        this.endAt = startAt.plus(VISIT_DURATION);
    }

    public void setBooked(boolean booked) {
        this.booked = booked;
    }
}
