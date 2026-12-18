package it.projectwork.easydoctor.entity;

import it.projectwork.easydoctor.constants.AppointmentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "appointments")
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "booking_code", nullable = false, unique = true, length = 24)
    private String bookingCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "slot_id", nullable = false)
    private TimeSlot slot;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_account_username")
    private UserAccount patientAccount;

    @Column(name = "patient_name", nullable = false, length = 120)
    private String patientName;

    @Column(name = "patient_email", nullable = false, length = 160)
    private String patientEmail;

    @Column(name = "patient_phone", nullable = false, length = 40)
    private String patientPhone;

    @Column(length = 1200)
    private String notes;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "cost", precision = 10, scale = 2)
    private BigDecimal cost;

    @OneToMany(mappedBy = "appointment")
    @OrderBy("uploadedAt DESC")
    private List<MedicalReport> reports = new ArrayList<>();

    protected Appointment() {
    }

    public Appointment(String bookingCode, TimeSlot slot, UserAccount patientAccount,
                       String patientName, String patientEmail,
                       String patientPhone, String notes, BigDecimal cost,
                       AppointmentStatus status, LocalDateTime createdAt) {
        this.bookingCode = bookingCode;
        this.slot = slot;
        this.patientAccount = patientAccount;
        this.patientName = patientName;
        this.patientEmail = patientEmail;
        this.patientPhone = patientPhone;
        this.notes = notes;
        this.cost = cost;
        this.status = status;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public TimeSlot getSlot() {
        return slot;
    }

    public UserAccount getPatientAccount() {
        return patientAccount;
    }

    public void setPatientAccount(UserAccount patientAccount) {
        this.patientAccount = patientAccount;
    }

    public String getPatientName() {
        return patientName;
    }

    public String getPatientEmail() {
        return patientEmail;
    }

    public String getPatientPhone() {
        return patientPhone;
    }

    public String getNotes() {
        return notes;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public void setStatus(AppointmentStatus status) {
        this.status = status;
    }

    public void cancel(String reason) {
        status = AppointmentStatus.CANCELLED;
        cancellationReason = reason;
        slot.setBooked(false);
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public BigDecimal getCost() {
        return cost;
    }

    public void setCost(BigDecimal cost) {
        this.cost = cost;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public List<MedicalReport> getReports() {
        return reports;
    }
}
