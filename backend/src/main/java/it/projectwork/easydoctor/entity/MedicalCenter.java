package it.projectwork.easydoctor.entity;

import it.projectwork.easydoctor.constants.MedicalSpecialization;
import it.projectwork.easydoctor.util.MedicalSpecializationConverter;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "medical_centers")
public class MedicalCenter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 140)
    private String name;

    @Column(nullable = false, length = 240)
    private String address;

    @Column(length = 40)
    private String phone;

    @Column(nullable = false)
    private boolean active;

    @Column
    private Double latitude;

    @Column
    private Double longitude;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "medical_center_specializations",
            joinColumns = @JoinColumn(name = "medical_center_id"))
    @Column(name = "specialization", nullable = false, length = 80)
    @Convert(converter = MedicalSpecializationConverter.class)
    private Set<MedicalSpecialization> specializations = new LinkedHashSet<>();

    protected MedicalCenter() {
    }

    public MedicalCenter(String name, String address, String phone, Double latitude, Double longitude,
                         Set<MedicalSpecialization> specializations, boolean active) {
        this.name = name;
        this.address = address;
        this.phone = phone;
        this.latitude = latitude;
        this.longitude = longitude;
        this.specializations = new LinkedHashSet<>(specializations);
        this.active = active;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getAddress() { return address; }
    public String getPhone() { return phone; }
    public boolean isActive() { return active; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public Set<MedicalSpecialization> getSpecializations() { return specializations; }

    public void setName(String name) { this.name = name; }
    public void setAddress(String address) { this.address = address; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setActive(boolean active) { this.active = active; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public void setSpecializations(Set<MedicalSpecialization> specializations) {
        this.specializations.clear();
        this.specializations.addAll(specializations);
    }

    public boolean offers(MedicalSpecialization specialization) {
        return specializations.contains(specialization);
    }
}
