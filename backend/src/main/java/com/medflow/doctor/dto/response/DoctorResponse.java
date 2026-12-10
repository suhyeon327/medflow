package com.medflow.doctor.dto.response;

import com.medflow.doctor.entity.Doctor;
import lombok.Builder;
import lombok.Getter;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되고, types에 null이 있는 필드만 null일 수 있음
@Schema(requiredProperties = {
        "doctorId", "doctorName", "hospitalId", "hospitalName", "specialty", "contact"
})
@Getter
@Builder
public class DoctorResponse {

    private Long doctorId;
    private String doctorName;
    private Long hospitalId;
    private String hospitalName;
    @Schema(types = {"string", "null"}) private String specialty;   // 전문과목은 DB에서 null을 허용
    private String contact;   // 병원 대표번호

    public static DoctorResponse from(Doctor doctor) {
        return DoctorResponse.builder()
                .doctorId(doctor.getId())
                .doctorName(doctor.getName())
                .hospitalId(doctor.getHospital().getId())
                .hospitalName(doctor.getHospital().getName())
                .specialty(doctor.getSpecialty())
                .contact(doctor.getHospital().getTel())
                .build();
    }
}
