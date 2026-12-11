package com.medflow.hospital.controller;

import com.medflow.common.response.ApiResponse;
import com.medflow.doctor.dto.response.DoctorResponse;
import com.medflow.hospital.dto.response.HospitalDetailResponse;
import com.medflow.hospital.dto.response.HospitalPageResponse;
import com.medflow.hospital.dto.response.HospitalSummaryResponse;
import com.medflow.hospital.service.HospitalService;
import com.medflow.common.openapi.ApiErrorCodes;
import com.medflow.common.openapi.ApiSort;
import com.medflow.common.exception.ErrorCode;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/hospitals")
@RequiredArgsConstructor
@SecurityRequirements   // 인증 없이 호출 가능한 API이므로 전역 보안 요구사항을 적용하지 않음
@Tag(name = "병원 공개 조회", description = "인증 없이 이용 가능한 병원 및 소속 의사 조회 API")
public class HospitalController {

    private final HospitalService hospitalService;

    // 병원 목록 조회
    @Operation(summary = "병원 목록 및 검색", description = "운영 중인 병원을 병원명 오름차순으로 페이지 조회합니다. 검색어(keyword)를 지정하면 병원명 또는 주소에 검색어가 포함된 병원만 조회합니다(대소문자 무시, 앞뒤 공백 제거).")
    @ApiSort(rejectsUnknownProperty = true, description = "병원명 오름차순이 항상 먼저 적용되고, 지정한 정렬은 그 다음 기준으로 적용됩니다. Hospital 엔티티 속성명으로 지정합니다(형식: property,(asc|desc)). 존재하지 않는 속성이면 400을 반환합니다.")
    @GetMapping
    public ApiResponse<HospitalPageResponse> getHospitals(
            @RequestParam(required = false) String keyword,
            @ParameterObject @PageableDefault(size = 12) Pageable pageable
    ) {
        return ApiResponse.success(
                hospitalService.getAvailableHospitals(keyword, pageable)
        );
    }

    // 병원 상세 정보 조회
    @Operation(summary = "병원 상세 조회", description = "운영 중인 병원의 상세 정보를 조회합니다.")
    @ApiErrorCodes({ErrorCode.HOSPITAL_NOT_FOUND})
    @GetMapping("/{hospitalId}")
    public ApiResponse<HospitalDetailResponse> getDetailHospital(
            @PathVariable Long hospitalId
            ) {
        return ApiResponse.success(
                hospitalService.getDetailHospital(hospitalId)
        );
    }

    // 병원별 의사 목록 조회
    @Operation(summary = "병원별 의사 목록 조회", description = "승인 완료되고 활성화된 의사만 반환합니다.")
    @ApiErrorCodes({ErrorCode.HOSPITAL_NOT_FOUND})
    @GetMapping("/{hospitalId}/doctors")
    public ApiResponse<List<DoctorResponse>> getDoctors(
            @PathVariable Long hospitalId
    ) {
        return ApiResponse.success(
                hospitalService.getAvailableDoctors(hospitalId)
        );
    }

    // 전체 병원 및 의료진 통계 조회
    @Operation(summary = "병원·의료진 통계 조회", description = "운영 중인 병원 수와 승인 완료되고 활성화된 의사 수를 반환합니다.")
    @GetMapping("/summary")
    public ApiResponse<HospitalSummaryResponse> getHospitalSummary() {
        return ApiResponse.success(hospitalService.getSummary());
    }
}
