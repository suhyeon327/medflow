package com.medflow.doctor.service;

import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.doctor.dto.request.DoctorScheduleCreateRequest;
import com.medflow.doctor.dto.request.DoctorUpdateRequest;
import com.medflow.doctor.dto.response.DoctorProfileResponse;
import com.medflow.doctor.dto.response.DoctorScheduleDeleteResponse;
import com.medflow.doctor.dto.response.DoctorScheduleResponse;
import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorSchedule;
import com.medflow.doctor.entity.DoctorScheduleStatus;
import com.medflow.doctor.entity.DoctorStatus;
import com.medflow.doctor.repository.DoctorRepository;
import com.medflow.doctor.repository.DoctorScheduleRepository;
import com.medflow.hospital.entity.Hospital;
import com.medflow.hospital.repository.HospitalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class DoctorService {

    // 진료 슬롯 길이 (분), 시작·종료 시각도 이 단위에 맞춰야 함
    private static final int SLOT_MINUTES = 30;

    private final DoctorRepository doctorRepository;
    private final DoctorScheduleRepository doctorScheduleRepository;
    private final HospitalRepository hospitalRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public DoctorProfileResponse getDoctorProfile(Long userId) {
        Doctor doctor = getDoctorByUserId(userId);
        return DoctorProfileResponse.from(doctor);
    }

    public DoctorProfileResponse updateDoctorProfile(Long userId, DoctorUpdateRequest request) {
        Doctor doctor = getDoctorByUserId(userId);

        Hospital hospital = hospitalRepository.findById(request.getHospitalId())
                .orElseThrow(() -> new BusinessException(ErrorCode.HOSPITAL_NOT_FOUND));

        if (!doctor.getLicenseNumber().equals(request.getLicenseNumber())
                && doctorRepository.existsByLicenseNumber(request.getLicenseNumber())) {
            throw new BusinessException(ErrorCode.LICENSE_NUMBER_ALREADY_EXISTS);
        }

        doctor.update(
                hospital,
                request.getName(),
                request.getLicenseNumber(),
                request.getSpecialty()
        );

        return DoctorProfileResponse.from(doctor);
    }

    public List<DoctorScheduleResponse> createDoctorSchedules(
            Long userId,
            DoctorScheduleCreateRequest request
    ) {
        validateScheduleTimeRange(request);

        // 겹침 검사와 저장 사이에 같은 의사의 다른 요청이 끼어들지 못하도록 의사 행을 잠금
        Doctor doctor = doctorRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DOCTOR_NOT_FOUND));

        if (doctor.getStatus() != DoctorStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.DOCTOR_NOT_APPROVED);
        }

        if (doctorScheduleRepository.existsOverlappingSchedule(
                doctor.getId(), request.date(), request.startTime(), request.endTime()
        )) {
            throw new BusinessException(ErrorCode.SCHEDULE_NOT_AVAILABLE);
        }

        List<DoctorScheduleResponse> responses = new ArrayList<>();
        LocalTime start = request.startTime();

        while (start.isBefore(request.endTime())) {
            LocalTime next = start.plusMinutes(SLOT_MINUTES);

            if (next.isAfter(request.endTime())) {
                break;
            }

            DoctorSchedule schedule = DoctorSchedule.create(doctor, request.date(), start, next);
            try {
                responses.add(DoctorScheduleResponse.from(doctorScheduleRepository.saveAndFlush(schedule)));
            } catch (DataIntegrityViolationException e) {
                throw new BusinessException(ErrorCode.SCHEDULE_NOT_AVAILABLE);
            }

            start = next;
        }

        return responses;
    }

    private void validateScheduleTimeRange(DoctorScheduleCreateRequest request) {
        if (request.startTime() == null
                || request.endTime() == null
                || !request.endTime().isAfter(request.startTime())) {
            throw new BusinessException(ErrorCode.INVALID_SCHEDULE_TIME_RANGE);
        }

        // 30분 단위에 맞춰야 슬롯이 나누어 떨어지고, 슬롯 경계가 항상 같아짐
        if (!isOnSlotBoundary(request.startTime()) || !isOnSlotBoundary(request.endTime())) {
            throw new BusinessException(ErrorCode.INVALID_SCHEDULE_TIME_UNIT);
        }

        // 예약 생성과 같은 기준으로, 시작 시각이 현재 이후인 스케줄만 등록
        LocalDateTime start = LocalDateTime.of(request.date(), request.startTime());
        if (!start.isAfter(LocalDateTime.now(clock))) {
            throw new BusinessException(ErrorCode.PAST_SCHEDULE_NOT_ALLOWED);
        }
    }

    @Transactional(readOnly = true)
    public List<DoctorScheduleResponse> getDoctorSchedules(Long userId, LocalDate date) {
        Doctor doctor = getDoctorByUserId(userId);

        List<DoctorSchedule> schedules = date == null
                ? doctorScheduleRepository.findByDoctorIdAndStatusNot(
                        doctor.getId(), DoctorScheduleStatus.DELETED)
                : doctorScheduleRepository.findByDoctorIdAndDateAndStatusNot(
                        doctor.getId(), date, DoctorScheduleStatus.DELETED);

        return schedules
                .stream()
                .map(DoctorScheduleResponse::from)
                .toList();
    }

    // 진료 스케줄 삭제 (예약 가능한 본인 스케줄만)
    public DoctorScheduleDeleteResponse deleteDoctorSchedule(Long userId, Long scheduleId) {
        DoctorSchedule schedule = doctorScheduleRepository.findOwnScheduleForUpdate(scheduleId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND));

        schedule.delete();

        return DoctorScheduleDeleteResponse.from(schedule);
    }

    private boolean isOnSlotBoundary(LocalTime time) {
        return time.getMinute() % SLOT_MINUTES == 0
                && time.getSecond() == 0
                && time.getNano() == 0;
    }

    private Doctor getDoctorByUserId(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DOCTOR_NOT_FOUND));
    }
}
