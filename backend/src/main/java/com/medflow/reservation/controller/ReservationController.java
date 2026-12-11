package com.medflow.reservation.controller;

import com.medflow.security.principal.UserPrincipal;
import com.medflow.common.response.ApiResponse;
import com.medflow.reservation.dto.request.ReservationCreateRequest;
import com.medflow.reservation.dto.response.PatientReservationResponse;
import com.medflow.reservation.dto.response.PatientReservationPageResponse;
import com.medflow.reservation.entity.ReservationStatus;
import com.medflow.reservation.entity.ReservationPeriod;
import com.medflow.reservation.dto.response.ReservationCancelResponse;
import com.medflow.reservation.dto.response.ReservationCreateResponse;
import com.medflow.reservation.service.ReservationService;
import com.medflow.common.openapi.ApiErrorCodes;
import com.medflow.common.openapi.ApiSort;
import com.medflow.common.exception.ErrorCode;
import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;

import java.util.List;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('PATIENT')")
@RequestMapping("/api/v1/reservations")
@Tag(name = "환자 예약", description = "환자의 예약 생성, 조회, 취소 API")
public class ReservationController {

    private final ReservationService reservationService;

    // 예약 생성
    @Operation(summary = "진료 예약 생성", description = "예약 가능한 진료 스케줄을 예약합니다. 예약은 바로 승인(APPROVED) 상태가 되며 해당 스케줄은 예약됨 상태로 변경됩니다.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "진료 예약 생성 성공")
    @ApiErrorCodes({ErrorCode.PATIENT_NOT_FOUND, ErrorCode.SCHEDULE_NOT_FOUND, ErrorCode.SCHEDULE_NOT_AVAILABLE})
    @PostMapping
    public ResponseEntity<ApiResponse<ReservationCreateResponse>> createReservation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ReservationCreateRequest request
    ) {
        ReservationCreateResponse response = reservationService.createReservation(
                userPrincipal.getUserId(),
                request
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(response));
    }

    // 환자 예약 내역 조회
    @Operation(summary = "내 예약 목록 조회", description = "본인의 예약을 상태, 날짜, 병원, 의사, 기간(UPCOMING·TODAY·PAST) 조건으로 페이지 조회합니다. 작성한 문진이 있으면 문진 ID를 함께 반환합니다.")
    @ApiErrorCodes({ErrorCode.PATIENT_NOT_FOUND})
    @ApiSort(rejectsUnknownProperty = false, description = "정렬 조건은 적용되지 않습니다. period가 PAST이면 예약 날짜·시작 시간 내림차순, UPCOMING이면 예약 날짜·시작 시간 오름차순, 그 외에는 예약 날짜 내림차순·시작 시간 오름차순으로 정렬합니다.")
    @GetMapping("/patient")
    public ApiResponse<PatientReservationPageResponse> getPatientReservations(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long hospitalId,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) ReservationPeriod period,
            @ParameterObject @PageableDefault(size = 10) Pageable pageable
    ) {
        return ApiResponse.success(
                reservationService.getPatientReservations(userPrincipal.getUserId(), status, date, hospitalId, doctorId, period, pageable)
        );
    }

    // 환자 예약 취소
    @Operation(summary = "예약 취소", description = "본인의 예약을 취소하고 해당 진료 스케줄을 다시 예약 가능 상태로 되돌립니다. 완료되었거나 이미 취소된 예약은 취소할 수 없습니다.")
    @ApiErrorCodes({ErrorCode.PATIENT_NOT_FOUND, ErrorCode.RESERVATION_NOT_FOUND, ErrorCode.COMPLETED_RESERVATION, ErrorCode.RESERVATION_ALREADY_CANCELLED})
    @PatchMapping("/{reservationId}/cancel")
    public ApiResponse<ReservationCancelResponse> cancelReservation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long reservationId
    ) {
        return ApiResponse.success(
                reservationService.cancelReservation(
                        userPrincipal.getUserId(),
                        reservationId
                )
        );
    }
}
