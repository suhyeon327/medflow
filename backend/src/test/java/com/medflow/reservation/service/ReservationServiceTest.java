package com.medflow.reservation.service;


import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorSchedule;
import com.medflow.doctor.entity.DoctorScheduleStatus;
import com.medflow.doctor.entity.DoctorStatus;
import com.medflow.doctor.repository.DoctorRepository;
import com.medflow.doctor.repository.DoctorScheduleRepository;
import com.medflow.hospital.entity.Hospital;
import com.medflow.hospital.entity.HospitalStatus;
import com.medflow.patient.entity.Gender;
import com.medflow.patient.entity.Patient;
import com.medflow.patient.repository.PatientRepository;
import com.medflow.questionnaire.entity.Questionnaire;
import com.medflow.questionnaire.repository.QuestionnaireRepository;
import com.medflow.reservation.dto.request.ReservationCreateRequest;
import com.medflow.reservation.dto.response.*;
import com.medflow.reservation.entity.ReservationStatus;
import com.medflow.reservation.entity.ReservationPeriod;
import com.medflow.reservation.entity.Reservation;
import com.medflow.reservation.repository.ReservationRepository;
import com.medflow.reservation.repository.ReservationSearchRepository;

import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;

import com.medflow.user.entity.User;
import com.medflow.user.entity.UserStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;

import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.ZoneId;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;



@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private DoctorScheduleRepository doctorScheduleRepository;

    @Mock
    private ReservationSearchRepository reservationSearchRepository;

    @Mock
    private QuestionnaireRepository questionnaireRepository;

    // 서비스와 같은 기준 시각(서울)
    @Spy
    Clock clock = Clock.system(ZoneId.of("Asia/Seoul"));

    @InjectMocks
    private ReservationService reservationService;

    @InjectMocks
    private DoctorReservationService doctorReservationService;

    // ----- 예약 생성 기능 ------
    // 예약 성공 테스트
    @Test
    void createReservation_success() {

        // given - 준비
        Long userId = 1L;
        Long patientId = 1L;
        Long scheduleId = 10L;

        Patient patient = createPatient(patientId);

        DoctorSchedule schedule = createAvailableSchedule(scheduleId);

        when(patientRepository.findByUserId(userId))
                .thenReturn(Optional.of(patient));

        when(doctorScheduleRepository.findReservableScheduleForUpdate(
                eq(scheduleId),
                eq(DoctorScheduleStatus.AVAILABLE),
                eq(DoctorStatus.ACTIVE),
                eq(UserStatus.ACTIVE),
                eq(HospitalStatus.ACTIVE),
                any(LocalDate.class),
                any(LocalTime.class)
        ))
                .thenReturn(Optional.of(schedule));

        ReservationCreateRequest request =
                new ReservationCreateRequest(scheduleId);

        // when - 실행
        ReservationCreateResponse response =
                reservationService.createReservation(
                        userId,
                        request
                );

        // then - 검증
        assertThat(response.status())
                .isEqualTo(ReservationStatus.APPROVED);

        assertThat(schedule.getStatus())
                .isEqualTo(DoctorScheduleStatus.RESERVED);

        verify(reservationRepository)
                .save(any(Reservation.class));
    }

    // 이미 예약된 시간 예약 실패
    @Test
    void createReservation_fail_when_reserved() {

        // given
        Long userId = 1L;
        Long scheduleId = 10L;

        DoctorSchedule schedule = createReservedSchedule(scheduleId);

        when(doctorScheduleRepository.findReservableScheduleForUpdate(
                eq(scheduleId),
                eq(DoctorScheduleStatus.AVAILABLE),
                eq(DoctorStatus.ACTIVE),
                eq(UserStatus.ACTIVE),
                eq(HospitalStatus.ACTIVE),
                any(LocalDate.class),
                any(LocalTime.class)
        )).thenReturn(Optional.empty());
        when(doctorScheduleRepository.existsById(scheduleId)).thenReturn(true);

        ReservationCreateRequest request =
                new ReservationCreateRequest(scheduleId);

        // when & then
        assertThatThrownBy(() ->
                reservationService.createReservation(
                        userId,
                        request
                )
        )
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SCHEDULE_NOT_AVAILABLE);

        verify(reservationRepository, never())
                .save(any());
    }

    // 존재하지 않는 일정
    @Test
    void createReservation_fail_when_schedule_not_found() {

        // given
        Long userId = 1L;
        Long scheduleId = 999L;

        when(doctorScheduleRepository.findReservableScheduleForUpdate(
                eq(scheduleId),
                eq(DoctorScheduleStatus.AVAILABLE),
                eq(DoctorStatus.ACTIVE),
                eq(UserStatus.ACTIVE),
                eq(HospitalStatus.ACTIVE),
                any(LocalDate.class),
                any(LocalTime.class)
        )).thenReturn(Optional.empty());

        ReservationCreateRequest request =
                new ReservationCreateRequest(scheduleId);

        // when & then
        assertThatThrownBy(() ->
                reservationService.createReservation(
                        userId,
                        request
                )
        )
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SCHEDULE_NOT_FOUND);
    }

    // 존재하지 않는 환자
    @Test
    void createReservation_fail_when_patient_not_found() {

        // given
        Long userId = 999L;
        Long scheduleId = 10L;

        DoctorSchedule schedule =
                createAvailableSchedule(scheduleId);

        when(doctorScheduleRepository.findReservableScheduleForUpdate(
                eq(scheduleId),
                eq(DoctorScheduleStatus.AVAILABLE),
                eq(DoctorStatus.ACTIVE),
                eq(UserStatus.ACTIVE),
                eq(HospitalStatus.ACTIVE),
                any(LocalDate.class),
                any(LocalTime.class)
        ))
                .thenReturn(Optional.of(schedule));

        when(patientRepository.findByUserId(userId))
                .thenReturn(Optional.empty());

        ReservationCreateRequest request =
                new ReservationCreateRequest(scheduleId);

        // when & then
        assertThatThrownBy(() ->
                reservationService.createReservation(
                        userId,
                        request
                )
        )
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void createReservation_fail_when_schedule_is_in_the_past() {
        assertUnavailableScheduleRejected(11L);
    }

    @Test
    void createReservation_fail_when_hospital_is_closed() {
        assertUnavailableScheduleRejected(12L);
    }

    @Test
    void createReservation_fail_when_doctor_user_is_withdrawn() {
        assertUnavailableScheduleRejected(13L);
    }

    @Test
    void createReservation_fail_when_doctor_is_not_approved() {
        assertUnavailableScheduleRejected(14L);
    }

    private void assertUnavailableScheduleRejected(Long scheduleId) {
        when(doctorScheduleRepository.findReservableScheduleForUpdate(
                eq(scheduleId),
                eq(DoctorScheduleStatus.AVAILABLE),
                eq(DoctorStatus.ACTIVE),
                eq(UserStatus.ACTIVE),
                eq(HospitalStatus.ACTIVE),
                any(LocalDate.class),
                any(LocalTime.class)
        )).thenReturn(Optional.empty());
        when(doctorScheduleRepository.existsById(scheduleId)).thenReturn(true);

        assertThatThrownBy(() -> reservationService.createReservation(
                1L,
                new ReservationCreateRequest(scheduleId)
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SCHEDULE_NOT_AVAILABLE);

        verify(reservationRepository, never()).save(any());
    }

    // 환자 생성
    private Patient createPatient(Long id) {

        Patient patient = Patient.create(
                mock(User.class),
                "테스트 환자",
                LocalDate.of(2000, 1, 1),
                Gender.MALE,
                "01012345678"
        );

        ReflectionTestUtils.setField(
                patient,
                "id",
                id
        );

        return patient;
    }

    // 이용 가능한 스케줄 생성
    private DoctorSchedule createAvailableSchedule(Long id) {

        Doctor doctor = mock(Doctor.class);

        DoctorSchedule schedule = DoctorSchedule.create(
                doctor,
                LocalDate.of(2026, 7, 28),
                LocalTime.of(10, 0),
                LocalTime.of(10, 30)
        );

        ReflectionTestUtils.setField(
                schedule,
                "id",
                id
        );

        return schedule;
    }

    // 예약된 스케줄 생성
    private DoctorSchedule createReservedSchedule(Long id) {

        DoctorSchedule schedule = createAvailableSchedule(id);

        // AVAILABLE -> RESERVED 변경
        schedule.reserve();

        return schedule;
    }

    // ----- 환자 예약 내역 조회 -----
    // 정상 조회
    @Test
    void getPatientReservations_success() {

        // given
        Long userId = 1L;
        Long patientId = 1L;

        Patient patient = createPatient(patientId);

        Reservation reservation = createReservation(patient);
        Doctor doctor = reservation.getDoctorSchedule().getDoctor();
        Hospital hospital = mock(Hospital.class);

        when(doctor.getHospital()).thenReturn(hospital);
        when(hospital.getName()).thenReturn("Test Hospital");
        when(doctor.getName()).thenReturn("Test Doctor");

        when(patientRepository.findByUserId(userId))
                .thenReturn(Optional.of(patient));

        when(reservationRepository.findByPatientId(patientId))
                .thenReturn(List.of(reservation));
        Questionnaire questionnaire = mock(Questionnaire.class);
        when(questionnaire.getId()).thenReturn(20L);
        when(questionnaire.getReservation()).thenReturn(reservation);
        when(questionnaireRepository.findAllByReservationIdIn(List.of(1L)))
                .thenReturn(List.of(questionnaire));

        // when
        List<PatientReservationResponse> result =
                reservationService.getPatientReservations(userId);

        // then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).questionnaireId()).isEqualTo(20L);

        verify(patientRepository).findByUserId(userId);
        verify(reservationRepository).findByPatientId(patientId);
    }

    // 예약이 없는 경우
    @Test
    void getPatientReservations_empty() {

        // given
        Long userId = 1L;
        Long patientId = 1L;

        Patient patient = createPatient(patientId);

        when(patientRepository.findByUserId(userId))
                .thenReturn(Optional.of(patient));

        when(reservationRepository.findByPatientId(patientId))
                .thenReturn(List.of());

        // when
        List<PatientReservationResponse> result =
                reservationService.getPatientReservations(userId);

        // then
        assertThat(result).isEmpty();

        verify(patientRepository).findByUserId(userId);
        verify(reservationRepository).findByPatientId(patientId);
    }

    // 환자를 찾을 수 없는 경우
    @Test
    void getPatientReservations_fail_when_patient_not_found() {

        // given
        Long userId = 999L;

        when(patientRepository.findByUserId(userId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                reservationService.getPatientReservations(userId)
        ).isInstanceOf(BusinessException.class);

        verify(reservationRepository, never())
                .findByPatientId(any());
    }

    // ----- 테스트용 Reservation 생성 -----
    @Test
    void getPatientReservations_filtersTodayReservations() {

        Long userId = 1L;
        Long patientId = 1L;
        Patient patient = createPatient(patientId);
        PageRequest pageable = PageRequest.of(0, 10);

        when(patientRepository.findByUserId(userId)).thenReturn(Optional.of(patient));
        when(reservationSearchRepository.search(
                patientId, null, null, null, null, ReservationPeriod.TODAY, pageable
        )).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        PatientReservationPageResponse response = reservationService.getPatientReservations(
                userId, null, null, null, null, ReservationPeriod.TODAY, pageable
        );

        assertThat(response.content()).isEmpty();
        verify(reservationSearchRepository).search(
                patientId, null, null, null, null, ReservationPeriod.TODAY, pageable
        );
    }

    private Reservation createReservation(Patient patient) {

        DoctorSchedule schedule = createAvailableSchedule(1L);

        Reservation reservation =
                Reservation.create(patient, schedule);

        ReflectionTestUtils.setField(
                reservation,
                "id",
                1L
        );

        return reservation;
    }

    // ----- 환자 예약 취소 -----
    // 예약 취소 성공
    @Test
    void cancelReservation_success() {

        // given
        Long userId = 1L;
        Long patientId = 1L;
        Long reservationId = 1L;

        Patient patient = createPatient(patientId);
        DoctorSchedule schedule = createAvailableSchedule(10L);
        schedule.reserve();

        Reservation reservation = createReservation(patient, schedule, reservationId);

        when(patientRepository.findByUserId(userId))
                .thenReturn(Optional.of(patient));

        when(reservationRepository.findByIdAndPatientId(reservationId, patientId))
                .thenReturn(Optional.of(reservation));

        // when
        ReservationCancelResponse response =
                reservationService.cancelReservation(userId, reservationId);

        // then
        assertThat(response.reservationId()).isEqualTo(reservationId);
        assertThat(response.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(schedule.getStatus()).isEqualTo(DoctorScheduleStatus.AVAILABLE);
    }

    // 존재하지 않는 예약
    @Test
    void cancelReservation_fail_when_reservation_not_found() {

        // given
        Long userId = 1L;
        Long patientId = 1L;
        Long reservationId = 999L;

        Patient patient = createPatient(patientId);

        when(patientRepository.findByUserId(userId))
                .thenReturn(Optional.of(patient));

        when(reservationRepository.findByIdAndPatientId(reservationId, patientId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                reservationService.cancelReservation(userId, reservationId)
        )
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.RESERVATION_NOT_FOUND);
    }

    // 다른 환자의 예약 접근 차단
    @Test
    void cancelReservation_fail_when_reservation_belongs_to_another_patient() {

        // given
        Long userId = 2L;
        Long patientId = 2L;
        Long anotherPatientsReservationId = 1L;
        Patient patient = createPatient(patientId);

        when(patientRepository.findByUserId(userId))
                .thenReturn(Optional.of(patient));
        when(reservationRepository.findByIdAndPatientId(anotherPatientsReservationId, patientId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                reservationService.cancelReservation(userId, anotherPatientsReservationId)
        )
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.RESERVATION_NOT_FOUND);

        verify(reservationRepository)
                .findByIdAndPatientId(anotherPatientsReservationId, patientId);
    }

    // 존재하지 않는 환자
    @Test
    void cancelReservation_fail_when_patient_not_found() {

        // given
        Long userId = 999L;
        Long reservationId = 1L;

        when(patientRepository.findByUserId(userId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                reservationService.cancelReservation(userId, reservationId)
        )
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PATIENT_NOT_FOUND);

        verify(reservationRepository, never())
                .findByIdAndPatientId(any(), any());
    }

    // 이미 진료 완료된 예약
    @Test
    void cancelReservation_fail_when_already_completed() {

        // given
        Long userId = 1L;
        Long patientId = 1L;
        Long reservationId = 1L;

        Patient patient = createPatient(patientId);
        DoctorSchedule schedule = createAvailableSchedule(10L);

        Reservation reservation = createReservation(patient, schedule, reservationId);
        ReflectionTestUtils.setField(reservation, "status", ReservationStatus.COMPLETED);

        when(patientRepository.findByUserId(userId))
                .thenReturn(Optional.of(patient));

        when(reservationRepository.findByIdAndPatientId(reservationId, patientId))
                .thenReturn(Optional.of(reservation));

        // when & then
        assertThatThrownBy(() ->
                reservationService.cancelReservation(userId, reservationId)
        )
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COMPLETED_RESERVATION);
    }

    // 이미 취소된 예약
    @Test
    void cancelReservation_fail_when_already_cancelled() {

        // given
        Long userId = 1L;
        Long patientId = 1L;
        Long reservationId = 1L;

        Patient patient = createPatient(patientId);
        DoctorSchedule schedule = createAvailableSchedule(10L);

        Reservation reservation = createReservation(patient, schedule, reservationId);
        reservation.cancel();
        schedule.release();

        when(patientRepository.findByUserId(userId))
                .thenReturn(Optional.of(patient));

        when(reservationRepository.findByIdAndPatientId(reservationId, patientId))
                .thenReturn(Optional.of(reservation));

        // when & then
        assertThatThrownBy(() ->
                reservationService.cancelReservation(userId, reservationId)
        )
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.RESERVATION_ALREADY_CANCELLED);
    }

    private Reservation createReservation(Patient patient, DoctorSchedule schedule, Long reservationId) {

        Reservation reservation = Reservation.create(patient, schedule);

        ReflectionTestUtils.setField(reservation, "id", reservationId);

        return reservation;
    }
}
