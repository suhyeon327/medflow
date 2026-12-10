package com.medflow.patient.service;

import com.medflow.common.exception.ErrorCode;
import com.medflow.common.exception.BusinessException;
import com.medflow.patient.dto.request.PatientUpdateRequest;
import com.medflow.patient.dto.response.PatientResponse;
import com.medflow.patient.entity.Gender;
import com.medflow.patient.entity.Patient;
import com.medflow.patient.repository.PatientRepository;
import com.medflow.user.entity.User;
import com.medflow.user.entity.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PatientServiceTest {

    @Mock
    private PatientRepository patientRepository;

    private PatientService patientService;

    @BeforeEach
    void setUp() {
        patientService = new PatientService(patientRepository);
    }

    @Test
    void 환자_프로필을_조회한다() {
        // given
        Long userId = 1L;
        Patient patient = Patient.create(
                User.create("patient@example.com", "password", UserRole.PATIENT),
                "홍길동",
                LocalDate.of(1999, 5, 20),
                Gender.MALE,
                "01012345678"
        );
        when(patientRepository.findByUserId(userId)).thenReturn(Optional.of(patient));

        // when
        PatientResponse response = patientService.getPatientProfile(userId);

        // then
        assertThat(response.name()).isEqualTo("홍길동");
        assertThat(response.birth()).isEqualTo(LocalDate.of(1999, 5, 20));
        assertThat(response.gender()).isEqualTo(Gender.MALE);
        assertThat(response.phone()).isEqualTo("01012345678");
    }

    @Test
    void 환자_프로필을_수정한다() {
        // given
        Long userId = 1L;
        Patient patient = Patient.create(
                User.create("patient@example.com", "password", UserRole.PATIENT),
                "홍길동",
                LocalDate.of(1999, 5, 20),
                Gender.MALE,
                "01012345678"
        );
        PatientUpdateRequest request = new PatientUpdateRequest(
                "김환자",
                LocalDate.of(2000, 1, 1),
                Gender.FEMALE,
                "01087654321"
        );
        when(patientRepository.findByUserId(userId)).thenReturn(Optional.of(patient));

        // when
        PatientResponse response = patientService.updatePatientProfile(userId, request);

        // then
        assertThat(response.name()).isEqualTo("김환자");
        assertThat(response.birth()).isEqualTo(LocalDate.of(2000, 1, 1));
        assertThat(response.gender()).isEqualTo(Gender.FEMALE);
        assertThat(response.phone()).isEqualTo("01087654321");
        verify(patientRepository).findByUserId(userId);
    }

    @Test
    void 하이픈이_포함된_전화번호로_수정하면_숫자만_저장된다() {
        // given
        Long userId = 1L;
        Patient patient = Patient.create(
                User.create("patient@example.com", "password", UserRole.PATIENT),
                "홍길동",
                LocalDate.of(1999, 5, 20),
                Gender.MALE,
                "01012345678"
        );
        PatientUpdateRequest request = new PatientUpdateRequest(
                "홍길동",
                LocalDate.of(1999, 5, 20),
                Gender.MALE,
                "010-8765-4321"
        );
        when(patientRepository.findByUserId(userId)).thenReturn(Optional.of(patient));

        // when
        PatientResponse response = patientService.updatePatientProfile(userId, request);

        // then
        assertThat(patient.getPhone()).isEqualTo("01087654321");
        assertThat(response.phone()).isEqualTo("01087654321");
    }

    @Test
    void 존재하지_않는_환자_프로필_조회는_실패한다() {
        // given
        Long userId = 999L;
        when(patientRepository.findByUserId(userId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> patientService.getPatientProfile(userId))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PATIENT_NOT_FOUND);
    }

    @Test
    void 존재하지_않는_환자_프로필_수정은_실패한다() {
        // given
        Long userId = 999L;
        PatientUpdateRequest request = new PatientUpdateRequest(
                "김환자", LocalDate.of(2000, 1, 1), Gender.FEMALE, "01087654321"
        );
        when(patientRepository.findByUserId(userId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> patientService.updatePatientProfile(userId, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PATIENT_NOT_FOUND);
    }
}
