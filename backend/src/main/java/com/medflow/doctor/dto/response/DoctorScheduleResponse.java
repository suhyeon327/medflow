package com.medflow.doctor.dto.response;

import com.medflow.doctor.entity.DoctorSchedule;

import java.time.LocalDate;
import java.time.LocalTime;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되며 null이 되지 않음
@Schema(requiredProperties = {
        "scheduleId", "date", "startTime", "endTime"
})
public record DoctorScheduleResponse(
        Long scheduleId,

        LocalDate date,

        LocalTime startTime,

        LocalTime endTime
) {

    public static DoctorScheduleResponse from(
            DoctorSchedule doctorSchedule
    ){

        return new DoctorScheduleResponse(

                doctorSchedule.getId(),

                doctorSchedule.getDate(),

                doctorSchedule.getStartTime(),

                doctorSchedule.getEndTime()

        );

    }
}
