package com.medflow.hospital.dto.response;

import com.medflow.hospital.entity.Hospital;
import com.medflow.hospital.entity.HospitalStatus;

import java.time.LocalDateTime;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되고, types에 null이 있는 필드만 null일 수 있음
@Schema(requiredProperties = {
        "id", "name", "address", "region", "tel", "status", "createdAt", "updatedAt",
        "deletedAt"
})
public record AdminHospitalResponse(
        Long id,
        String name,
        String address,
        String region,
        String tel,
        HospitalStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        @Schema(types = {"string", "null"}) LocalDateTime deletedAt   // 삭제(종료)되지 않은 병원은 null
) {

    public static AdminHospitalResponse from(Hospital hospital) {

        return new AdminHospitalResponse(
                hospital.getId(),
                hospital.getName(),
                hospital.getAddress(),
                hospital.getRegion(),
                hospital.getTel(),
                hospital.getStatus(),
                hospital.getCreatedAt(),
                hospital.getUpdatedAt(),
                hospital.getDeletedAt()
        );
    }
}
