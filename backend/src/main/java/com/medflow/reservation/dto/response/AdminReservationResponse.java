package com.medflow.reservation.dto.response;

import com.medflow.reservation.entity.Reservation;
import com.medflow.reservation.entity.ReservationStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되며 null이 되지 않음
@Schema(requiredProperties = {
        "reservationId", "hospitalId", "hospitalName", "doctorId", "doctorName", "patientId",
        "patientName", "reservationDate", "startTime", "endTime", "reservationStatus",
        "createdAt"
})
public record AdminReservationResponse(
        Long reservationId,
        Long hospitalId,
        String hospitalName,
        Long doctorId,
        String doctorName,
        Long patientId,
        String patientName,
        LocalDate reservationDate,
        LocalTime startTime,
        LocalTime endTime,
        ReservationStatus reservationStatus,
        LocalDateTime createdAt
) {

    public static AdminReservationResponse from(Reservation reservation) {
        return new AdminReservationResponse(
                reservation.getId(),
                reservation.getDoctorSchedule().getDoctor().getHospital().getId(),
                reservation.getDoctorSchedule().getDoctor().getHospital().getName(),
                reservation.getDoctorSchedule().getDoctor().getId(),
                reservation.getDoctorSchedule().getDoctor().getName(),
                reservation.getPatient().getId(),
                reservation.getPatient().getName(),
                reservation.getDoctorSchedule().getDate(),
                reservation.getDoctorSchedule().getStartTime(),
                reservation.getDoctorSchedule().getEndTime(),
                reservation.getStatus(),
                reservation.getCreatedAt()
        );
    }
}
