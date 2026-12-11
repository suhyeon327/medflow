package com.medflow.doctor.controller;

import com.medflow.common.response.ApiResponse;
import com.medflow.doctor.dto.request.DoctorUpdateRequest;
import com.medflow.doctor.dto.response.AdminDoctorApproveResponse;
import com.medflow.doctor.dto.response.AdminDoctorDetailResponse;
import com.medflow.doctor.dto.response.AdminDoctorPageResponse;
import com.medflow.doctor.dto.response.AdminDoctorRejectResponse;
import com.medflow.doctor.entity.DoctorStatus;
import com.medflow.doctor.service.AdminDoctorService;
import com.medflow.common.openapi.ApiErrorCodes;
import com.medflow.common.openapi.ApiSort;
import com.medflow.common.exception.ErrorCode;
import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/doctors")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "관리자 의사 관리", description = "관리자의 의사 조회, 수정, 승인 및 반려 API")
public class AdminDoctorController {

    private final AdminDoctorService adminDoctorService;

    // 의사 상세 조회
    @Operation(summary = "의사 관리 상세 조회", description = "승인 상태와 관계없이 의사의 상세 정보를 조회합니다.")
    @ApiErrorCodes({ErrorCode.DOCTOR_NOT_FOUND})
    @GetMapping("/{doctorId}")
    public ApiResponse<AdminDoctorDetailResponse> getDoctorDetail(
            @PathVariable Long doctorId
    ) {
        return ApiResponse.success(adminDoctorService.getDoctorDetail(doctorId));
    }

    // 의사 승인 대기 목록 조회
    @Operation(summary = "의사 관리 목록 조회", description = "의사 목록을 페이지 단위로 조회합니다. 승인 상태로 필터링할 수 있으며 기본 정렬은 최근 등록순입니다.")
    @ApiSort(rejectsUnknownProperty = true, description = "Doctor 엔티티 속성명으로 정렬합니다(형식: property,(asc|desc), 여러 개 지정 가능). 지정하지 않으면 createdAt,DESC입니다. 존재하지 않는 속성이면 400을 반환합니다.")
    @GetMapping
    public ApiResponse<AdminDoctorPageResponse> getDoctors(
            @RequestParam(required = false) DoctorStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ApiResponse.success(
                adminDoctorService.getDoctors(status, pageable)
        );
    }

    // 의사 정보 수정
    @Operation(summary = "의사 정보 수정", description = "소속 병원, 이름, 면허번호, 전문 분야를 수정합니다. 승인 상태와 관계없이 수정할 수 있고 상태는 유지됩니다.")
    @ApiErrorCodes({ErrorCode.DOCTOR_NOT_FOUND, ErrorCode.HOSPITAL_NOT_FOUND, ErrorCode.LICENSE_NUMBER_ALREADY_EXISTS})
    @PutMapping("/{doctorId}")
    public ApiResponse<AdminDoctorDetailResponse> updateDoctor(
            @PathVariable Long doctorId,
            @Valid @RequestBody DoctorUpdateRequest request
    ) {
        return ApiResponse.success(adminDoctorService.updateDoctor(doctorId, request));
    }

    // 의사 승인
    @Operation(summary = "의사 승인", description = "승인 대기 중인 의사를 승인(ACTIVE) 상태로 변경합니다.")
    @ApiErrorCodes({ErrorCode.DOCTOR_NOT_FOUND, ErrorCode.INVALID_DOCTOR_STATUS})
    @PatchMapping("/{doctorId}/approve")
    public ApiResponse<AdminDoctorApproveResponse> approveDoctor(
            @PathVariable Long doctorId
    ) {
        return ApiResponse.success(adminDoctorService.approveDoctor(doctorId));
    }

    // 의사 반려
    @Operation(summary = "의사 반려", description = "승인 대기 중인 의사를 반려(REJECTED) 상태로 변경합니다.")
    @ApiErrorCodes({ErrorCode.DOCTOR_NOT_FOUND, ErrorCode.INVALID_DOCTOR_STATUS})
    @PatchMapping("/{doctorId}/reject")
    public ApiResponse<AdminDoctorRejectResponse> rejectDoctor(
            @PathVariable Long doctorId
    ) {
        return ApiResponse.success(adminDoctorService.rejectDoctor(doctorId));
    }
}
