package com.medflow.hospital.service;

import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.hospital.dto.request.AdminHospitalCreateRequest;
import com.medflow.hospital.dto.request.AdminHospitalUpdateRequest;
import com.medflow.hospital.dto.response.AdminHospitalDeleteResponse;
import com.medflow.hospital.dto.response.AdminHospitalPageResponse;
import com.medflow.hospital.dto.response.AdminHospitalResponse;
import com.medflow.hospital.entity.Hospital;
import com.medflow.hospital.entity.HospitalStatus;
import com.medflow.hospital.repository.HospitalRepository;
import com.medflow.reservation.entity.ReservationStatus;
import com.medflow.reservation.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class AdminHospitalService {

    private final HospitalRepository hospitalRepository;
    private final ReservationRepository reservationRepository;
    private final Clock clock;

    // 병원 등록
    public AdminHospitalResponse createHospital(AdminHospitalCreateRequest request) {

        if (hospitalRepository.existsByName(request.name())) {
            throw new BusinessException(ErrorCode.HOSPITAL_ALREADY_EXISTS);
        }

        Hospital hospital = Hospital.create(
                request.name(),
                request.address(),
                request.region(),
                request.tel()
        );

        Hospital savedHospital = hospitalRepository.save(hospital);

        return AdminHospitalResponse.from(savedHospital);
    }

    // 병원 관리 목록 조회
    @Transactional(readOnly = true)
    public AdminHospitalPageResponse getHospitals(Pageable pageable) {

        return AdminHospitalPageResponse.from(
                hospitalRepository.findAll(pageable).map(AdminHospitalResponse::from)
        );
    }

    // 병원 정보 수정
    public AdminHospitalResponse updateHospital(
            Long hospitalId,
            AdminHospitalUpdateRequest request
    ) {
        Hospital hospital = hospitalRepository.findByIdForUpdate(hospitalId)
                .orElseThrow(() -> new BusinessException(ErrorCode.HOSPITAL_NOT_FOUND));

        if (!hospital.getName().equals(request.name()) && hospitalRepository.existsByName(request.name())) {
            throw new BusinessException(ErrorCode.HOSPITAL_ALREADY_EXISTS);
        }

        if (hospital.getStatus() == HospitalStatus.ACTIVE
                && request.status() == HospitalStatus.CLOSED) {
            validateHospitalCanClose(hospitalId);
        }

        hospital.update(
                request.name(),
                request.address(),
                request.region(),
                request.tel(),
                request.status()
        );

        return AdminHospitalResponse.from(hospital);
    }

    // 병원 삭제
    public AdminHospitalDeleteResponse deleteHospital(Long hospitalId) {

        Hospital hospital = hospitalRepository.findByIdForUpdate(hospitalId)
                .orElseThrow(() -> new BusinessException(ErrorCode.HOSPITAL_NOT_FOUND));

        validateHospitalCanClose(hospitalId);

        hospital.delete(LocalDateTime.now(clock));

        return AdminHospitalDeleteResponse.from(hospital);
    }

    private void validateHospitalCanClose(Long hospitalId) {
        LocalDateTime now = LocalDateTime.now(clock);
        boolean hasUpcomingReservations = reservationRepository
                .existsUpcomingReservationByHospitalIdAndStatus(
                        hospitalId,
                        ReservationStatus.APPROVED,
                        now.toLocalDate(),
                        now.toLocalTime()
                );

        if (hasUpcomingReservations) {
            throw new BusinessException(ErrorCode.HOSPITAL_HAS_UPCOMING_RESERVATIONS);
        }
    }
}
