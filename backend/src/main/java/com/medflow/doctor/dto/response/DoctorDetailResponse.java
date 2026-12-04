package com.medflow.doctor.dto.response;

import com.medflow.doctor.entity.Doctor;

public record DoctorDetailResponse(
        Long doctorId,
        String doctorName,
        Long hospitalId,
        String hospitalName,
        String specialty,
        String introduction,
        String contact   // 병원 대표번호
) {

    public static DoctorDetailResponse from(Doctor doctor) {
        return new DoctorDetailResponse(
                doctor.getId(),
                doctor.getName(),
                doctor.getHospital().getId(),
                doctor.getHospital().getName(),
                doctor.getSpecialty(),
                doctor.getIntroduction(),
                doctor.getHospital().getTel()
        );
    }
}
