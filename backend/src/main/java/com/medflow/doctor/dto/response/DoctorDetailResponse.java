package com.medflow.doctor.dto.response;

import com.medflow.doctor.entity.Doctor;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되고, types에 null이 있는 필드만 null일 수 있음
@Schema(requiredProperties = {
        "doctorId", "doctorName", "hospitalId", "hospitalName", "specialty", "contact"
})
public record DoctorDetailResponse(
        Long doctorId,
        String doctorName,
        Long hospitalId,
        String hospitalName,
        @Schema(types = {"string", "null"}) String specialty,   // 전문과목은 DB에서 null을 허용
        String contact   // 병원 대표번호
) {

    public static DoctorDetailResponse from(Doctor doctor) {
        return new DoctorDetailResponse(
                doctor.getId(),
                doctor.getName(),
                doctor.getHospital().getId(),
                doctor.getHospital().getName(),
                doctor.getSpecialty(),
                doctor.getHospital().getTel()
        );
    }
}
