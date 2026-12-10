package com.medflow.reservation.dto.response;

import com.medflow.reservation.entity.Reservation;
import com.medflow.reservation.entity.ReservationStatus;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되며 null이 되지 않음
@Schema(requiredProperties = {
        "reservationId", "status"
})
public record ReservationCancelResponse(
        Long reservationId,
        ReservationStatus status
) {

    public static ReservationCancelResponse from(Reservation reservation) {
        return new ReservationCancelResponse(
                reservation.getId(),
                reservation.getStatus()
        );
    }
}
