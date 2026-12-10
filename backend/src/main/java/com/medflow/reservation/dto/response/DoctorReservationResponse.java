package com.medflow.reservation.dto.response;

import com.medflow.reservation.entity.Reservation;
import com.medflow.reservation.entity.ReservationStatus;

import java.time.LocalDate;
import java.time.LocalTime;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되고, types에 null이 있는 필드만 null일 수 있음
@Schema(requiredProperties = {
        "reservationId", "patientName", "reservationDate", "startTime", "endTime",
        "reservationStatus", "questionnaireId"
})
public record DoctorReservationResponse(
        Long reservationId,
        String patientName,
        LocalDate reservationDate,
        LocalTime startTime,
        LocalTime endTime,
        ReservationStatus reservationStatus,
        @Schema(types = {"integer", "null"}) Long questionnaireId   // 문진을 작성하지 않은 예약은 null
) {

    public static DoctorReservationResponse from(Reservation reservation, Long questionnaireId) {
        return new DoctorReservationResponse(
                reservation.getId(),
                reservation.getPatient().getName(),
                reservation.getDoctorSchedule().getDate(),
                reservation.getDoctorSchedule().getStartTime(),
                reservation.getDoctorSchedule().getEndTime(),
                reservation.getStatus(),
                questionnaireId
        );
    }
}
