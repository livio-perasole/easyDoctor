package it.projectwork.easydoctor.entity;

import it.projectwork.easydoctor.constants.MedicalSpecialization;
import it.projectwork.easydoctor.util.MedicalSpecializationConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "doctors")
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Convert(converter = MedicalSpecializationConverter.class)
    @Column(nullable = false, length = 80)
    private MedicalSpecialization specialty;

    @Column(nullable = false, length = 1200)
    private String bio;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "consultation_fee", precision = 10, scale = 2)
    private BigDecimal consultationFee;

    @ManyToOne(fetch = jakarta.persistence.FetchType.LAZY)
    @JoinColumn(name = "medical_center_id")
    private MedicalCenter medicalCenter;

    protected Doctor() {
    }

    public Doctor(String name, MedicalSpecialization specialty, String bio, MedicalCenter medicalCenter,
                  BigDecimal consultationFee, boolean active) {
        this.name = name;
        this.specialty = specialty;
        this.bio = bio;
        this.medicalCenter = medicalCenter;
        this.consultationFee = consultationFee;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public MedicalSpecialization getSpecialty() {
        return specialty;
    }

    public void setSpecialty(MedicalSpecialization specialty) {
        this.specialty = specialty;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public boolean isActive() {
        return active;
    }

    public MedicalCenter getMedicalCenter() {
        return medicalCenter;
    }

    public BigDecimal getConsultationFee() {
        return consultationFee;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public void setMedicalCenter(MedicalCenter medicalCenter) {
        this.medicalCenter = medicalCenter;
    }


    public void setConsultationFee(BigDecimal consultationFee) {
        this.consultationFee = consultationFee;
    }
}
