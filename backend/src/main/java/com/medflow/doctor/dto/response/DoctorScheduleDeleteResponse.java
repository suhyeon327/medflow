package com.medflow.doctor.dto.response;

import com.medflow.doctor.entity.DoctorSchedule;

public record DoctorScheduleDeleteResponse(
        Long scheduleId,
        String message
) {
    public static DoctorScheduleDeleteResponse from(DoctorSchedule doctorSchedule) {
        return new DoctorScheduleDeleteResponse(
                doctorSchedule.getId(),
                "진료 일정이 삭제되었습니다."
        );
    }
}
