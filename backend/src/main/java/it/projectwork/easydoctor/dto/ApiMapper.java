package it.projectwork.easydoctor.dto;

import it.projectwork.easydoctor.entity.Appointment;
import it.projectwork.easydoctor.entity.Doctor;
import it.projectwork.easydoctor.entity.MedicalCenter;
import it.projectwork.easydoctor.entity.MedicalReport;
import it.projectwork.easydoctor.entity.TimeSlot;

import java.util.List;

public final class ApiMapper {

    private ApiMapper() {
    }

    public static DoctorResponse toDoctorResponse(Doctor doctor) {
        return new DoctorResponse(doctor.getId(), doctor.getName(), doctor.getSpecialty().name(),
                doctor.getSpecialty().getLabel(), doctor.getBio(), doctor.getConsultationFee(), doctor.isActive(),
                toMedicalCenterResponse(doctor.getMedicalCenter()));
    }

    public static SlotResponse toSlotResponse(TimeSlot slot) {
        Doctor doctor = slot.getDoctor();
        DoctorSummaryResponse doctorResponse = new DoctorSummaryResponse(
                doctor.getId(), doctor.getName(), doctor.getSpecialty().name(), doctor.getSpecialty().getLabel(),
                toMedicalCenterResponse(doctor.getMedicalCenter())
        );
        return new SlotResponse(slot.getId(), doctorResponse, slot.getStartAt(), slot.getEndAt(), slot.isBooked());
    }

    public static AppointmentResponse toAppointmentResponse(Appointment appointment) {
        return toAppointmentResponse(appointment, true);
    }

    public static AppointmentResponse toPublicAppointmentResponse(Appointment appointment) {
        return toAppointmentResponse(appointment, false);
    }

    private static AppointmentResponse toAppointmentResponse(Appointment appointment, boolean includeReports) {
        return new AppointmentResponse(
                appointment.getId(),
                appointment.getBookingCode(),
                toSlotResponse(appointment.getSlot()),
                appointment.getPatientName(),
                appointment.getPatientEmail(),
                appointment.getPatientPhone(),
                appointment.getNotes(),
                appointment.getCancellationReason(),
                appointment.getStatus(),
                appointment.getCost(),
                appointment.getCreatedAt(),
                includeReports ? appointment.getReports().stream().map(ApiMapper::toMedicalReportResponse).toList()
                        : List.of()
        );
    }

    public static MedicalCenterResponse toMedicalCenterResponse(MedicalCenter center) {
        if (center == null) return null;
        List<SpecializationResponse> specializations = center.getSpecializations().stream()
                .sorted()
                .map(value -> new SpecializationResponse(value.name(), value.getLabel()))
                .toList();
        return new MedicalCenterResponse(center.getId(), center.getName(), center.getAddress(), center.getPhone(),
                center.getLatitude(), center.getLongitude(),
                specializations);
    }

    public static MedicalReportResponse toMedicalReportResponse(MedicalReport report) {
        return new MedicalReportResponse(report.getId(), report.getOriginalFilename(), report.getContentType(),
                report.getFileSize(), report.getUploadedAt());
    }
}
