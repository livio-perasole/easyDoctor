package it.projectwork.easydoctor.constants;

import java.util.Arrays;

public enum MedicalSpecialization {
    CARDIOLOGY("Cardiologia"),
    DERMATOLOGY("Dermatologia"),
    ORTHOPEDICS("Ortopedia"),
    RADIOLOGY("Radiologia"),
    NEUROLOGY("Neurologia");

    private final String label;

    MedicalSpecialization(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static MedicalSpecialization fromValue(String value) {
        return Arrays.stream(values())
                .filter(item -> item.name().equalsIgnoreCase(value) || item.label.equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Specializzazione non valida: " + value));
    }
}
