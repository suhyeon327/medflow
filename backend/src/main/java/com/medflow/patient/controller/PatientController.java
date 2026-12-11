package com.medflow.patient.controller;

import com.medflow.security.principal.UserPrincipal;
import com.medflow.common.response.ApiResponse;
import com.medflow.patient.dto.request.PatientUpdateRequest;
import com.medflow.patient.dto.response.PatientResponse;
import com.medflow.patient.service.PatientService;
import com.medflow.common.openapi.ApiErrorCodes;
import com.medflow.common.exception.ErrorCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@PreAuthorize("hasRole('PATIENT')")
@RequestMapping("/api/v1/patients")
@RequiredArgsConstructor
@Tag(name = "환자 프로필", description = "환자 본인의 프로필 API")
public class PatientController {

    private final PatientService patientService;

    // 환자 프로필 조회
    @Operation(summary = "내 환자 프로필 조회", description = "로그인한 환자의 프로필 정보를 조회합니다.")
    @ApiErrorCodes({ErrorCode.PATIENT_NOT_FOUND})
    @GetMapping("/profile")
    public ApiResponse<PatientResponse> getPatientProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        return ApiResponse.success(
                patientService.getPatientProfile(
                        userPrincipal.getUserId()
                )
        );
    }

    // 환자 정보 수정
    @Operation(summary = "내 환자 프로필 수정", description = "로그인한 환자의 이름, 생년월일, 성별, 연락처를 수정합니다.")
    @ApiErrorCodes({ErrorCode.PATIENT_NOT_FOUND})
    @PutMapping("/profile")
    public ApiResponse<PatientResponse> updatePatientProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody PatientUpdateRequest request
    ) {
        return ApiResponse.success(
                patientService.updatePatientProfile(
                        userPrincipal.getUserId(),
                        request
                )
        );
    }
}
