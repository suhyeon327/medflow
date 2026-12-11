package com.medflow.doctor.controller;

import com.medflow.security.principal.UserPrincipal;
import com.medflow.common.response.ApiResponse;
import com.medflow.doctor.dto.request.DoctorScheduleCreateRequest;
import com.medflow.doctor.dto.request.DoctorUpdateRequest;
import com.medflow.doctor.dto.response.DoctorProfileResponse;
import com.medflow.doctor.dto.response.DoctorScheduleDeleteResponse;
import com.medflow.doctor.dto.response.DoctorScheduleResponse;
import com.medflow.doctor.service.DoctorService;
import com.medflow.common.openapi.ApiErrorCodes;
import com.medflow.common.exception.ErrorCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('DOCTOR')")
@RequestMapping("/api/v1/doctors")
@Tag(name = "의사 프로필 및 진료 스케줄", description = "의사 본인의 프로필과 진료 스케줄 관리 API")
public class DoctorController {

    private final DoctorService doctorService;

    @Operation(summary = "내 의사 프로필 조회", description = "로그인한 의사의 프로필 정보를 조회합니다.")
    @ApiErrorCodes({ErrorCode.DOCTOR_NOT_FOUND})
    @GetMapping("/profile")
    public ApiResponse<DoctorProfileResponse> getDoctorProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        return ApiResponse.success(doctorService.getDoctorProfile(userPrincipal.getUserId()));
    }

    @Operation(summary = "내 의사 프로필 수정", description = "승인 대기 또는 반려 상태에서만 소속 병원, 이름, 면허번호, 전문 분야를 수정할 수 있습니다. 수정하면 승인 대기 상태가 됩니다.")
    @ApiErrorCodes({ErrorCode.DOCTOR_NOT_FOUND, ErrorCode.HOSPITAL_NOT_FOUND, ErrorCode.LICENSE_NUMBER_ALREADY_EXISTS, ErrorCode.INVALID_DOCTOR_STATUS})
    @PutMapping("/profile")
    public ApiResponse<DoctorProfileResponse> updateDoctorProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody DoctorUpdateRequest request
    ) {
        return ApiResponse.success(
                doctorService.updateDoctorProfile(userPrincipal.getUserId(), request)
        );
    }

    @Operation(summary = "진료 스케줄 등록", description = "승인된 의사가 지정한 시간 범위를 30분 단위 슬롯으로 나누어 등록합니다. 시작·종료 시각은 30분 단위여야 하며, 지난 시각이나 기존 스케줄과 겹치는 시간은 등록할 수 없습니다.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "진료 스케줄 등록 성공")
    @ApiErrorCodes({ErrorCode.INVALID_SCHEDULE_TIME_RANGE, ErrorCode.INVALID_SCHEDULE_TIME_UNIT, ErrorCode.PAST_SCHEDULE_NOT_ALLOWED, ErrorCode.DOCTOR_NOT_FOUND, ErrorCode.DOCTOR_NOT_APPROVED, ErrorCode.SCHEDULE_NOT_AVAILABLE})
    @PostMapping("/schedules")
    public ResponseEntity<ApiResponse<List<DoctorScheduleResponse>>> createDoctorSchedules(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody DoctorScheduleCreateRequest request
    ) {
        List<DoctorScheduleResponse> response = doctorService.createDoctorSchedules(
                userPrincipal.getUserId(),
                request
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(response));
    }

    @Operation(summary = "내 진료 스케줄 조회", description = "삭제되지 않은 본인의 진료 스케줄을 조회합니다. 날짜를 지정하면 해당 날짜만 조회합니다.")
    @ApiErrorCodes({ErrorCode.DOCTOR_NOT_FOUND})
    @GetMapping("/schedules")
    public ApiResponse<List<DoctorScheduleResponse>> getDoctorSchedules(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ApiResponse.success(
                doctorService.getDoctorSchedules(userPrincipal.getUserId(), date)
        );
    }

    @Operation(summary = "진료 스케줄 삭제", description = "예약 가능 상태인 본인의 진료 스케줄만 삭제 상태로 변경합니다.")
    @ApiErrorCodes({ErrorCode.SCHEDULE_NOT_FOUND, ErrorCode.SCHEDULE_NOT_DELETABLE})
    @DeleteMapping("/schedules/{scheduleId}")
    public ApiResponse<DoctorScheduleDeleteResponse> deleteDoctorSchedule(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long scheduleId
    ) {
        return ApiResponse.success(
                doctorService.deleteDoctorSchedule(userPrincipal.getUserId(), scheduleId)
        );
    }
}
