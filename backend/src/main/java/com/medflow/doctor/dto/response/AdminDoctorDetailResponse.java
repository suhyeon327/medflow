package com.medflow.doctor.dto.response;

import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorStatus;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되고, types에 null이 있는 필드만 null일 수 있음
@Schema(requiredProperties = {
        "doctorId", "doctorName", "licenseNumber", "hospitalId", "hospitalName", "email",
        "specialty", "status"
})
public record AdminDoctorDetailResponse(
        Long doctorId,
        String doctorName,
        String licenseNumber,
        Long hospitalId,
        String hospitalName,
        String email,
        @Schema(types = {"string", "null"}) String specialty,   // 전문과목은 DB에서 null을 허용
        DoctorStatus status
) {

    public static AdminDoctorDetailResponse from(Doctor doctor) {
        return new AdminDoctorDetailResponse(
                doctor.getId(),
                doctor.getName(),
                doctor.getLicenseNumber(),
                doctor.getHospital().getId(),
                doctor.getHospital().getName(),
                doctor.getUser().getEmail(),
                doctor.getSpecialty(),
                doctor.getStatus()
        );
    }
}
