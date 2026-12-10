package com.medflow.doctor.dto.response;

import com.medflow.doctor.entity.Doctor;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되며 null이 되지 않음
@Schema(requiredProperties = {
        "doctorId", "message"
})
public record AdminDoctorApproveResponse(
        Long doctorId,
        String message
) {

    public static AdminDoctorApproveResponse from(Doctor doctor) {
        return new AdminDoctorApproveResponse(doctor.getId(), "의사 인증되었습니다.");
    }
}
