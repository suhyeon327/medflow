package com.medflow.doctor.dto.response;

import com.medflow.doctor.entity.DoctorSchedule;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되며 null이 되지 않음
@Schema(requiredProperties = {
        "scheduleId", "message"
})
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
