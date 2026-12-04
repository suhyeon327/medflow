package com.medflow.doctor.service;

import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorStatus;
import com.medflow.doctor.repository.DoctorRepository;
import com.medflow.hospital.entity.Hospital;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminDoctorServiceTest {

    @Mock
    private DoctorRepository doctorRepository;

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
