package com.medflow.doctor.service;

import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.doctor.dto.request.DoctorUpdateRequest;
import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorStatus;
import com.medflow.doctor.repository.DoctorRepository;
import com.medflow.hospital.entity.Hospital;
import com.medflow.hospital.repository.HospitalRepository;
import com.medflow.user.entity.User;
import com.medflow.user.entity.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminDoctorServiceTest {

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private HospitalRepository hospitalRepository;

    @InjectMocks
    private AdminDoctorService adminDoctorService;

    @Test
    void 상태로_의사를_페이징_조회한다() {
        PageRequest pageable = PageRequest.of(1, 20);
        Doctor doctor = doctor();
        when(doctorRepository.findAllByStatus(DoctorStatus.PENDING, pageable))
                .thenReturn(new PageImpl<>(List.of(doctor), pageable, 21));

        var response = adminDoctorService.getDoctors(DoctorStatus.PENDING, pageable);

        assertThat(response.content()).singleElement().satisfies(item -> {
            assertThat(item.doctorId()).isEqualTo(1L);
            assertThat(item.hospitalName()).isEqualTo("메드플로우 병원");
        });
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(20);
        assertThat(response.totalElements()).isEqualTo(21);
        assertThat(response.totalPages()).isEqualTo(2);
        verify(doctorRepository, never()).findAll(pageable);
    }

    @Test
    void 상태가_없으면_전체_의사를_페이징_조회한다() {
        PageRequest pageable = PageRequest.of(0, 20);
        when(doctorRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        var response = adminDoctorService.getDoctors(null, pageable);

        assertThat(response.content()).isEmpty();
        verify(doctorRepository).findAll(pageable);
    }

    @Test
    void 관리자는_승인된_의사_정보를_수정하고_상태는_유지된다() {
        Doctor doctor = activeDoctor();
        Hospital newHospital = Hospital.create("새 병원", "서울시 서초구", "서울", "02-1111-2222");
        when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
        when(hospitalRepository.findById(2L)).thenReturn(Optional.of(newHospital));
        when(doctorRepository.existsByLicenseNumber("LICENSE-NEW")).thenReturn(false);

        var response = adminDoctorService.updateDoctor(1L, updateRequest(2L, "LICENSE-NEW"));

        assertThat(response.doctorName()).isEqualTo("김의사");
        assertThat(response.licenseNumber()).isEqualTo("LICENSE-NEW");
        assertThat(response.hospitalName()).isEqualTo("새 병원");
        assertThat(response.specialty()).isEqualTo("내과");
        assertThat(doctor.getStatus()).isEqualTo(DoctorStatus.ACTIVE);
    }

    @Test
    void 면허번호를_바꾸지_않으면_중복_검사를_하지_않는다() {
        Doctor doctor = activeDoctor();
        when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
        when(hospitalRepository.findById(2L)).thenReturn(Optional.of(doctor.getHospital()));

        adminDoctorService.updateDoctor(1L, updateRequest(2L, "LICENSE-001"));

        verify(doctorRepository, never()).existsByLicenseNumber(any());
    }

    @Test
    void 다른_의사의_면허번호로_수정하면_예외가_발생한다() {
        Doctor doctor = activeDoctor();
        when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
        when(hospitalRepository.findById(2L)).thenReturn(Optional.of(doctor.getHospital()));
        when(doctorRepository.existsByLicenseNumber("LICENSE-DUP")).thenReturn(true);

        assertThatThrownBy(() -> adminDoctorService.updateDoctor(1L, updateRequest(2L, "LICENSE-DUP")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.LICENSE_NUMBER_ALREADY_EXISTS);
        assertThat(doctor.getLicenseNumber()).isEqualTo("LICENSE-001");
    }

    @Test
    void 존재하지_않는_병원으로_수정하면_예외가_발생한다() {
        when(doctorRepository.findById(1L)).thenReturn(Optional.of(activeDoctor()));
        when(hospitalRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminDoctorService.updateDoctor(1L, updateRequest(99L, "LICENSE-001")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.HOSPITAL_NOT_FOUND);
    }

    @Test
    void 존재하지_않는_의사를_수정하면_예외가_발생한다() {
        when(doctorRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminDoctorService.updateDoctor(99L, updateRequest(2L, "LICENSE-001")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DOCTOR_NOT_FOUND);
    }

    private Doctor activeDoctor() {
        Hospital hospital = Hospital.create("메드플로우 병원", "서울시 강남구", "서울", "02-0000-0000");
        User user = User.create("doctor@test.com", "password", UserRole.DOCTOR);
        Doctor doctor = Doctor.create(user, hospital, "홍길동", "LICENSE-001", "외과");
        doctor.approve();
        return doctor;
    }

    private DoctorUpdateRequest updateRequest(Long hospitalId, String licenseNumber) {
        DoctorUpdateRequest request = new DoctorUpdateRequest();
        ReflectionTestUtils.setField(request, "hospitalId", hospitalId);
        ReflectionTestUtils.setField(request, "name", "김의사");
        ReflectionTestUtils.setField(request, "licenseNumber", licenseNumber);
        ReflectionTestUtils.setField(request, "specialty", "내과");
        return request;
    }

    private Doctor doctor() {
        Doctor doctor = mock(Doctor.class);
        Hospital hospital = mock(Hospital.class);
        when(doctor.getId()).thenReturn(1L);
        when(doctor.getName()).thenReturn("홍길동");
        when(doctor.getHospital()).thenReturn(hospital);
        when(hospital.getName()).thenReturn("메드플로우 병원");
        when(doctor.getLicenseNumber()).thenReturn("LICENSE-001");
        when(doctor.getStatus()).thenReturn(DoctorStatus.PENDING);
        return doctor;
    }
}
