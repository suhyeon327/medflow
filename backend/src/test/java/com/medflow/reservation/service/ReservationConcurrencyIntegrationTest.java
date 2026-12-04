package com.medflow.reservation.service;

import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorSchedule;
import com.medflow.hospital.entity.Hospital;
import com.medflow.patient.entity.Gender;
import com.medflow.patient.entity.Patient;
import com.medflow.reservation.dto.request.ReservationCreateRequest;
import com.medflow.user.entity.User;
import com.medflow.user.entity.UserRole;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

// 여러 환자가 같은 슬롯을 동시에 예약해도 한 건만 예약되는지 실제 DB로 검증
@SpringBootTest
@ActiveProfiles("test")
class ReservationConcurrencyIntegrationTest {

    // 커넥션 풀 기본 크기(10) 안에서 모든 요청이 동시에 실행되도록 설정
    private static final int REQUEST_COUNT = 10;

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long hospitalId;
    private Long doctorUserId;
    private Long doctorId;
    private Long scheduleId;
    private final List<Long> patientUserIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        transactionTemplate.executeWithoutResult(status -> {
            Hospital hospital = Hospital.create("예약 동시성 테스트 병원", "서울시 강남구", "서울", "02-0000-0000");
            entityManager.persist(hospital);

            User doctorUser = User.create("reservation-doctor-" + suffix + "@test.com", "password", UserRole.DOCTOR);
            entityManager.persist(doctorUser);
            Doctor doctor = Doctor.create(doctorUser, hospital, "의사", "RES-LICENSE-" + suffix);
            doctor.approve();
            entityManager.persist(doctor);

            DoctorSchedule schedule = DoctorSchedule.create(
                    doctor, LocalDate.now().plusDays(7), LocalTime.of(9, 0), LocalTime.of(9, 30)
            );
            entityManager.persist(schedule);

            // 요청마다 서로 다른 환자
            for (int i = 0; i < REQUEST_COUNT; i++) {
                User patientUser = User.create(
                        "reservation-patient-" + suffix + "-" + i + "@test.com", "password", UserRole.PATIENT
                );
                entityManager.persist(patientUser);
                entityManager.persist(Patient.create(
                        patientUser, "환자" + i, LocalDate.of(1990, 1, 1), Gender.MALE, "0100000000" + i
                ));
                patientUserIds.add(patientUser.getId());
            }

            hospitalId = hospital.getId();
            doctorUserId = doctorUser.getId();
            doctorId = doctor.getId();
            scheduleId = schedule.getId();
        });
    }

    @AfterEach
    void tearDown() {
        // 실제로 커밋된 데이터이므로 테스트마다 직접 정리
        jdbcTemplate.update("delete from reservations where doctor_schedule_id = ?", scheduleId);
        jdbcTemplate.update("delete from doctor_schedules where id = ?", scheduleId);
        jdbcTemplate.update("delete from doctors where id = ?", doctorId);
        for (Long patientUserId : patientUserIds) {
            jdbcTemplate.update("delete from patients where user_id = ?", patientUserId);
            jdbcTemplate.update("delete from users where id = ?", patientUserId);
        }
        jdbcTemplate.update("delete from users where id = ?", doctorUserId);
        jdbcTemplate.update("delete from hospitals where id = ?", hospitalId);
    }

    @Test
    void 여러_환자가_같은_슬롯을_동시에_예약하면_한_건만_예약된다() throws Exception {
        List<Outcome> outcomes = reserveConcurrently();

        // 한 건만 성공하고 나머지는 모두 예약 불가로 정상 응답
        assertThat(outcomes)
                .filteredOn(outcome -> outcome == Outcome.SUCCESS).hasSize(1);
        assertThat(outcomes)
                .filteredOn(outcome -> outcome == Outcome.SCHEDULE_NOT_AVAILABLE).hasSize(REQUEST_COUNT - 1);

        Integer reservationCount = jdbcTemplate.queryForObject(
                "select count(*) from reservations where doctor_schedule_id = ?", Integer.class, scheduleId
        );
        assertThat(reservationCount).isEqualTo(1);

        String scheduleStatus = jdbcTemplate.queryForObject(
                "select status from doctor_schedules where id = ?", String.class, scheduleId
        );
        assertThat(scheduleStatus).isEqualTo("RESERVED");
    }

    // 모든 요청을 준비시킨 뒤 동시에 출발시킴
    private List<Outcome> reserveConcurrently() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(REQUEST_COUNT);
        CountDownLatch ready = new CountDownLatch(REQUEST_COUNT);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Outcome>> futures = patientUserIds.stream()
                    .map(patientUserId -> executor.submit(() -> {
                        ready.countDown();
                        start.await();
                        return reserve(patientUserId);
                    }))
                    .toList();

            ready.await();
            start.countDown();

            List<Outcome> outcomes = new ArrayList<>();
            for (Future<Outcome> future : futures) {
                outcomes.add(future.get(30, TimeUnit.SECONDS));
            }
            return outcomes;
        } finally {
            executor.shutdownNow();
        }
    }

    private Outcome reserve(Long patientUserId) {
        try {
            reservationService.createReservation(patientUserId, new ReservationCreateRequest(scheduleId));
            return Outcome.SUCCESS;
        } catch (BusinessException e) {
            if (e.getErrorCode() == ErrorCode.SCHEDULE_NOT_AVAILABLE) {
                return Outcome.SCHEDULE_NOT_AVAILABLE;
            }
            return Outcome.UNEXPECTED_ERROR;
        } catch (RuntimeException e) {
            // 데드락 등 예상하지 못한 예외도 결과로 집계해 전체 분포를 확인
            return Outcome.UNEXPECTED_ERROR;
        }
    }

    private enum Outcome {
        SUCCESS,
        SCHEDULE_NOT_AVAILABLE,
        UNEXPECTED_ERROR
    }
}
