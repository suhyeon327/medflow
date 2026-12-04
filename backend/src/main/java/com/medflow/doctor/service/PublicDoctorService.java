package com.medflow.doctor.service;

import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.doctor.dto.response.AvailableDoctorScheduleResponse;
import com.medflow.doctor.dto.response.DoctorDetailResponse;
import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorSchedule;
import com.medflow.doctor.entity.DoctorScheduleStatus;
import com.medflow.doctor.entity.DoctorStatus;
import com.medflow.doctor.repository.DoctorRepository;
import com.medflow.doctor.repository.DoctorScheduleRepository;
import com.medflow.hospital.entity.HospitalStatus;
import com.medflow.user.entity.UserStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicDoctorService {

    private final DoctorRepository doctorRepository;
    private final DoctorScheduleRepository doctorScheduleRepository;
    private final Clock clock;

    public DoctorDetailResponse getDoctor(Long doctorId) {
        return DoctorDetailResponse.from(getActiveDoctor(doctorId));
    }

    public List<AvailableDoctorScheduleResponse> getAvailableDoctorSchedules(
            Long doctorId,
            LocalDate date
    ) {
        getActiveDoctor(doctorId);

        // 지난 시간대는 예약할 수 없으므로 현재 시각 이후 스케줄만 조회
        LocalDateTime now = LocalDateTime.now(clock);

        List<DoctorSchedule> schedules = date == null
                ? doctorScheduleRepository.findUpcomingByDoctorIdAndStatus(
                        doctorId,
                        DoctorScheduleStatus.AVAILABLE,
                        now.toLocalDate(),
                        now.toLocalTime()
                )
                : doctorScheduleRepository.findUpcomingByDoctorIdAndStatusAndDate(
                        doctorId,
                        DoctorScheduleStatus.AVAILABLE,
                        date,
                        now.toLocalDate(),
                        now.toLocalTime()
                );

        return schedules
                .stream()
                .map(AvailableDoctorScheduleResponse::from)
                .toList();
    }

    private Doctor getActiveDoctor(Long doctorId) {
        return doctorRepository.findByIdAndStatusAndUserStatusAndHospitalStatus(
                        doctorId,
                        DoctorStatus.ACTIVE,
                        UserStatus.ACTIVE,
                        HospitalStatus.ACTIVE
                )
                .orElseThrow(() -> new BusinessException(ErrorCode.DOCTOR_NOT_FOUND));
    }
}
