package com.medflow.reservation.controller;

import com.medflow.security.principal.UserPrincipal;
import com.medflow.common.response.ApiResponse;
import com.medflow.reservation.dto.request.ReservationStatusUpdateRequest;
import com.medflow.reservation.dto.response.DoctorReservationPageResponse;
import com.medflow.reservation.dto.response.DoctorReservationPatientResponse;
import com.medflow.reservation.dto.response.ReservationStatusResponse;
import com.medflow.reservation.entity.ReservationStatus;
import com.medflow.reservation.service.DoctorReservationService;
import com.medflow.common.openapi.ApiErrorCodes;
import com.medflow.common.openapi.ApiSort;
import com.medflow.common.exception.ErrorCode;
import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/doctors/reservations")
@PreAuthorize("hasRole('DOCTOR')")
@Tag(name = "의사 예약", description = "담당 의사의 예약 조회 및 진료 완료 처리 API")
public class DoctorReservationController {

    private final DoctorReservationService doctorReservationService;

    @Operation(summary = "의사 예약 목록 조회", description = "예약 날짜와 상태를 선택적으로 조합하여 조회합니다.")
    @ApiErrorCodes({ErrorCode.DOCTOR_NOT_FOUND})
    @ApiSort(rejectsUnknownProperty = false, description = "지원 속성: reservationDate, startTime, reservationStatus (형식: property,(asc|desc)). 그 외 속성은 무시됩니다. 적용할 정렬이 없으면 reservationDate 오름차순, startTime 오름차순으로 정렬합니다.")
    @GetMapping
    public ApiResponse<DoctorReservationPageResponse> getDoctorReservations(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) ReservationStatus status,
            @ParameterObject @PageableDefault(size = 10) Pageable pageable
    ) {
        return ApiResponse.success(
                doctorReservationService.getDoctorReservations(userPrincipal.getUserId(), date, status, pageable)
        );
    }

    @Operation(summary = "예약 환자 정보 조회", description = "로그인한 의사에게 접수된 예약의 환자 정보를 조회합니다.")
    @ApiErrorCodes({ErrorCode.DOCTOR_NOT_FOUND, ErrorCode.RESERVATION_NOT_FOUND, ErrorCode.PATIENT_NOT_FOUND})
    @GetMapping("/{reservationId}/patient")
    public ApiResponse<DoctorReservationPatientResponse> getReservationPatient(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long reservationId
    ) {
        return ApiResponse.success(
                doctorReservationService.getReservationPatient(userPrincipal.getUserId(), reservationId)
        );
    }

    @Operation(summary = "예약 진료 완료", description = "담당 의사가 APPROVED 예약을 COMPLETED 상태로 변경합니다.")
    @ApiErrorCodes({ErrorCode.DOCTOR_NOT_FOUND, ErrorCode.RESERVATION_NOT_FOUND, ErrorCode.INVALID_STATUS_CHANGE})
    @PatchMapping("/{reservationId}/status")
    public ApiResponse<ReservationStatusResponse> updateReservationStatus(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long reservationId,
            @Valid @RequestBody ReservationStatusUpdateRequest request
    ) {
        return ApiResponse.success(
                doctorReservationService.updateReservationStatus(
                        userPrincipal.getUserId(), reservationId, request.status()
                )
        );
    }
}
