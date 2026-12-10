package com.medflow.hospital.dto.response;

import com.medflow.hospital.entity.Hospital;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되며 null이 되지 않음
@Schema(requiredProperties = {
        "id", "name", "address", "region", "tel"
})
public record HospitalDetailResponse(
        Long id,
        String name,
        String address,
        String region,
        String tel
) {

    public static HospitalDetailResponse from(Hospital hospital) {

        return new HospitalDetailResponse(
                hospital.getId(),
                hospital.getName(),
                hospital.getAddress(),
                hospital.getRegion(),
                hospital.getTel()
        );
    }
}
