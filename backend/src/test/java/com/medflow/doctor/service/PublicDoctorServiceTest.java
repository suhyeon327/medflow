package com.medflow.doctor.service;

import com.medflow.common.exception.BusinessException;
import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorStatus;
import com.medflow.doctor.repository.DoctorRepository;
import com.medflow.hospital.entity.Hospital;
import com.medflow.hospital.entity.HospitalStatus;
import com.medflow.user.entity.UserStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicDoctorServiceTest {

    @Mock
    private DoctorRepository doctorRepository;

    // 서비스와 같은 기준 시각(서울)
    @Spy
    Clock clock = Clock.system(ZoneId.of("Asia/Seoul"));

    @InjectMocks
    private PublicDoctorService publicDoctorService;

    @Test
    void 공개_의사_상세를_조회한다() {
        Long doctorId = 1L;
        Doctor doctor = mock(Doctor.class);
        Hospital hospital = mock(Hospital.class);

        when(doctorRepository.findByIdAndStatusAndUserStatusAndHospitalStatus(
                doctorId, DoctorStatus.ACTIVE, UserStatus.ACTIVE, HospitalStatus.ACTIVE
        )).thenReturn(Optional.of(doctor));
        when(doctor.getId()).thenReturn(doctorId);
        when(doctor.getName()).thenReturn("홍길동");
        when(doctor.getHospital()).thenReturn(hospital);
        when(hospital.getId()).thenReturn(10L);
        when(hospital.getName()).thenReturn("메드플로우 병원");

        var response = publicDoctorService.getDoctor(doctorId);

        assertThat(response.doctorId()).isEqualTo(doctorId);
        assertThat(response.doctorName()).isEqualTo("홍길동");
        assertThat(response.hospitalId()).isEqualTo(10L);
    }

    @Test
    void 활성_의사가_없으면_공개_상세_조회에_실패한다() {
        Long doctorId = 999L;
        when(doctorRepository.findByIdAndStatusAndUserStatusAndHospitalStatus(
                doctorId, DoctorStatus.ACTIVE, UserStatus.ACTIVE, HospitalStatus.ACTIVE
        )).thenReturn(Optional.empty());

        assertThatThrownBy(() -> publicDoctorService.getDoctor(doctorId))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 종료된_병원_소속_의사는_공개_조회에_노출되지_않는다() {
        Long doctorId = 1L;
        when(doctorRepository.findByIdAndStatusAndUserStatusAndHospitalStatus(
                doctorId, DoctorStatus.ACTIVE, UserStatus.ACTIVE, HospitalStatus.ACTIVE
        )).thenReturn(Optional.empty());

        assertThatThrownBy(() -> publicDoctorService.getDoctor(doctorId))
                .isInstanceOf(BusinessException.class);
    }
}
