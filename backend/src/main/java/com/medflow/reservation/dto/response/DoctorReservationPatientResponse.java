package com.medflow.reservation.dto.response;

import com.medflow.patient.entity.Patient;
import com.medflow.patient.entity.Gender;
import com.medflow.reservation.entity.Reservation;
import com.medflow.reservation.entity.ReservationStatus;

import java.time.LocalDate;
import java.time.LocalTime;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되며 null이 되지 않음
@Schema(requiredProperties = {
        "patientId", "patientName", "gender", "birthDate", "phoneNumber", "reservationId",
        "reservationDate", "startTime", "endTime", "reservationStatus"
})
public record DoctorReservationPatientResponse(
        Long patientId,
        String patientName,
        Gender gender,
        LocalDate birthDate,
        String phoneNumber,
        Long reservationId,
        LocalDate reservationDate,
        LocalTime startTime,
        LocalTime endTime,
        ReservationStatus reservationStatus
) {

    public static DoctorReservationPatientResponse from(Reservation reservation) {

        Patient patient = reservation.getPatient();

        return new DoctorReservationPatientResponse(
                patient.getId(),
                patient.getName(),
                patient.getGender(),
                patient.getBirth(),
                patient.getPhone(),
                reservation.getId(),
                reservation.getDoctorSchedule().getDate(),
                reservation.getDoctorSchedule().getStartTime(),
                reservation.getDoctorSchedule().getEndTime(),
                reservation.getStatus()
        );
    }
}
