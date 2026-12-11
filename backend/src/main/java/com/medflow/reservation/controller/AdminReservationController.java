package com.medflow.reservation.controller;

import com.medflow.common.openapi.ApiSort;
import com.medflow.common.response.ApiResponse;
import com.medflow.reservation.dto.response.AdminReservationPageResponse;
import com.medflow.reservation.entity.ReservationStatus;
import com.medflow.reservation.service.AdminReservationService;
import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/reservations")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "관리자 예약 관리", description = "관리자의 전체 예약 조회 API")
public class AdminReservationController {

    private final AdminReservationService adminReservationService;

    // 관리자 전체 예약 조회 및 검색
    @Operation(summary = "전체 예약 조회 및 검색", description = "전체 예약을 병원, 의사, 환자, 날짜, 상태 조건으로 페이지 조회합니다. 기본 정렬은 예약 날짜 내림차순, 시작 시간 오름차순입니다.")
    @ApiSort(rejectsUnknownProperty = false, description = "지원 속성: reservationDate, startTime, reservationStatus, createdAt (형식: property,(asc|desc)). 그 외 속성은 무시됩니다. 적용할 정렬이 없으면 reservationDate 내림차순, startTime 오름차순으로 정렬합니다.")
    @GetMapping
    public ApiResponse<AdminReservationPageResponse> searchReservations(
            @RequestParam(required = false) Long hospitalId,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) ReservationStatus status,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable
    ) {
        return ApiResponse.success(
                adminReservationService.searchReservations(
                        hospitalId,
                        doctorId,
                        patientId,
                        date,
                        status,
                        pageable
                )
        );
    }
}
