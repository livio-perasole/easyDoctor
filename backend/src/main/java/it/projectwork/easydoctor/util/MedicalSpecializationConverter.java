package it.projectwork.easydoctor.util;

import it.projectwork.easydoctor.constants.MedicalSpecialization;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class MedicalSpecializationConverter implements AttributeConverter<MedicalSpecialization, String> {

    @Override
    public String convertToDatabaseColumn(MedicalSpecialization attribute) {
        return attribute == null ? null : attribute.name();
    }

    @Override
    public MedicalSpecialization convertToEntityAttribute(String value) {
        return value == null ? null : MedicalSpecialization.fromValue(value);
    }
}
