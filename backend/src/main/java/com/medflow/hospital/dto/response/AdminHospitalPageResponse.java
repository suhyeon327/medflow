package com.medflow.hospital.dto.response;

import org.springframework.data.domain.Page;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되며 null이 되지 않음
@Schema(requiredProperties = {
        "content", "page", "size", "totalElements", "totalPages"
})
public record AdminHospitalPageResponse(
        List<AdminHospitalResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static AdminHospitalPageResponse from(Page<AdminHospitalResponse> page) {
        return new AdminHospitalPageResponse(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }
}
