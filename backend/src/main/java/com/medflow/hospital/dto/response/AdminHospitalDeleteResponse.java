package com.medflow.hospital.dto.response;

import com.medflow.hospital.entity.Hospital;

import java.time.LocalDateTime;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되며 null이 되지 않음
@Schema(requiredProperties = {
        "hospitalId", "deletedAt", "message"
})
public record AdminHospitalDeleteResponse(
        Long hospitalId,
        LocalDateTime deletedAt,
        String message
) {
    public static AdminHospitalDeleteResponse from(Hospital hospital) {
        return new AdminHospitalDeleteResponse(
                hospital.getId(),
                hospital.getDeletedAt(),
                "병원 삭제가 완료되었습니다."
        );
    }
}
