package com.medflow.doctor.dto.response;

import org.springframework.data.domain.Page;

import java.util.List;

public record AdminDoctorPageResponse(
        List<AdminDoctorListResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static AdminDoctorPageResponse from(Page<AdminDoctorListResponse> page) {
        return new AdminDoctorPageResponse(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }
}
