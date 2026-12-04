package com.medflow.hospital.dto.response;

import org.springframework.data.domain.Page;

import java.util.List;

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
