package com.medflow.hospital.controller;

import com.medflow.common.response.ApiResponse;
import com.medflow.hospital.dto.response.AdminHospitalResponse;
import com.medflow.hospital.dto.request.AdminHospitalCreateRequest;
import com.medflow.hospital.dto.request.AdminHospitalUpdateRequest;
import com.medflow.hospital.dto.response.AdminHospitalDeleteResponse;
import com.medflow.hospital.dto.response.AdminHospitalPageResponse;
import com.medflow.hospital.service.AdminHospitalService;
import com.medflow.common.openapi.ApiErrorCodes;
import com.medflow.common.openapi.ApiSort;
import com.medflow.common.exception.ErrorCode;
import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/admin/hospitals")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "관리자 병원 관리", description = "관리자의 병원 등록, 조회, 수정, 삭제 API")
public class AdminHospitalController {

    private final AdminHospitalService adminHospitalService;

    // 병원 등록
    @Operation(summary = "병원 등록", description = "새 병원을 운영 상태로 등록합니다. 같은 이름의 병원은 등록할 수 없습니다.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "201",
            description = "병원 등록 성공",
            headers = @Header(
                    name = HttpHeaders.LOCATION,
                    description = "생성된 리소스 URI",
                    schema = @Schema(type = "string", example = "/api/v1/hospitals/{hospitalId}")
            )
    )
    @ApiErrorCodes({ErrorCode.HOSPITAL_ALREADY_EXISTS})
    @PostMapping
    public ResponseEntity<ApiResponse<AdminHospitalResponse>> createHospital(
            @Valid @RequestBody AdminHospitalCreateRequest request
            ) {
        AdminHospitalResponse response = adminHospitalService.createHospital(request);

        return ResponseEntity
                .created(URI.create("/api/v1/hospitals/" + response.id()))
                .body(ApiResponse.success(response));
    }

    // 병원 관리 목록 조회
    @Operation(summary = "병원 관리 목록 조회", description = "병원 목록을 페이지 단위로 조회합니다. 기본 정렬은 최근 등록순입니다.")
    @ApiSort(rejectsUnknownProperty = true, description = "Hospital 엔티티 속성명으로 정렬합니다(형식: property,(asc|desc), 여러 개 지정 가능). 지정하지 않으면 createdAt,DESC입니다. 존재하지 않는 속성이면 400을 반환합니다.")
    @GetMapping
    public ApiResponse<AdminHospitalPageResponse> getHospitals(
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ApiResponse.success(
                adminHospitalService.getHospitals(pageable)
        );
    }

    // 병원 정보 수정
    @Operation(summary = "병원 정보 수정", description = "병원명, 주소, 지역, 전화번호, 운영 상태를 수정합니다. 다가오는 승인 예약이 있으면 운영 중인 병원을 종료할 수 없습니다.")
    @ApiErrorCodes({ErrorCode.HOSPITAL_NOT_FOUND, ErrorCode.HOSPITAL_ALREADY_EXISTS, ErrorCode.HOSPITAL_HAS_UPCOMING_RESERVATIONS})
    @PutMapping("/{hospitalId}")
    public ApiResponse<AdminHospitalResponse> updateHospital(
            @PathVariable Long hospitalId,
            @Valid @RequestBody AdminHospitalUpdateRequest request
    ) {
        return ApiResponse.success(
                adminHospitalService.updateHospital(hospitalId, request)
        );
    }

    // 병원 삭제
    @Operation(summary = "병원 삭제", description = "병원을 종료 상태로 변경하고 소프트 삭제합니다. 다가오는 승인 예약이 있으면 삭제할 수 없습니다.")
    @ApiErrorCodes({ErrorCode.HOSPITAL_NOT_FOUND, ErrorCode.HOSPITAL_HAS_UPCOMING_RESERVATIONS})
    @DeleteMapping("/{hospitalId}")
    public ApiResponse<AdminHospitalDeleteResponse> deleteHospital(
            @PathVariable Long hospitalId
    ) {
        return ApiResponse.success(
                adminHospitalService.deleteHospital(hospitalId)
        );
    }
}
