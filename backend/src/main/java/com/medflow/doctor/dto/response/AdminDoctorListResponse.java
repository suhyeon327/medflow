package com.medflow.doctor.dto.response;

import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorStatus;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되며 null이 되지 않음
@Schema(requiredProperties = {
        "doctorId", "doctorName", "hospitalName", "licenseNumber", "status"
})
public record AdminDoctorListResponse(
        Long doctorId,
        String doctorName,
        String hospitalName,
        String licenseNumber,
        DoctorStatus status
) {

    public static AdminDoctorListResponse from(Doctor doctor) {
        return new AdminDoctorListResponse(
                doctor.getId(),
                doctor.getName(),
                doctor.getHospital().getName(),
                doctor.getLicenseNumber(),
                doctor.getStatus()
        );
    }
}