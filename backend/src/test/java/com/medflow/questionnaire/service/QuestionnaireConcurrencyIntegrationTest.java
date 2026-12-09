package com.medflow.questionnaire.service;

import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorSchedule;
import com.medflow.hospital.entity.Hospital;
import com.medflow.patient.entity.Gender;
import com.medflow.patient.entity.Patient;
import com.medflow.questionnaire.dto.request.QuestionnaireCreateRequest;
import com.medflow.reservation.entity.Reservation;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
import static org.awaitility.Awaitility.await;

// 같은 예약에 문진 작성 요청이 동시에 들어와도 한 건만 저장되고 나머지는 중복 오류(409)로 응답하는지 실제 DB로 검증
@SpringBootTest
@ActiveProfiles("test")
class QuestionnaireConcurrencyIntegrationTest {

    // 커넥션 풀 기본 크기(10) 안에서 모든 요청이 동시에 실행되도록 설정
    private static final int REQUEST_COUNT = 10;
    private static final long WAIT_SECONDS = 10;

    @Autowired
    private QuestionnaireService questionnaireService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long patientUserId;
    private Long doctorUserId;
    private Long hospitalId;
    private Long doctorId;
    private Long patientId;
    private Long scheduleId;
    private Long reservationId;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        transactionTemplate.executeWithoutResult(status -> {
            Hospital hospital = Hospital.create("문진 동시성 테스트 병원", "서울시 강남구", "서울", "02-0000-0000");
            entityManager.persist(hospital);

            User doctorUser = User.create("questionnaire-doctor-" + suffix + "@test.com", "password", UserRole.DOCTOR);
            entityManager.persist(doctorUser);
            Doctor doctor = Doctor.create(doctorUser, hospital, "의사", "QST-LICENSE-" + suffix);
            entityManager.persist(doctor);

            User patientUser = User.create("questionnaire-patient-" + suffix + "@test.com", "password", UserRole.PATIENT);
            entityManager.persist(patientUser);
            Patient patient = Patient.create(patientUser, "환자", LocalDate.of(1990, 1, 1), Gender.MALE, "010" + suffix);
            entityManager.persist(patient);

            // 문진은 진료 시작 전에만 작성할 수 있으므로 미래 일정 사용
            DoctorSchedule schedule = DoctorSchedule.create(
                    doctor, LocalDate.now().plusDays(7), LocalTime.of(9, 0), LocalTime.of(9, 30)
            );
            entityManager.persist(schedule);
            Reservation reservation = Reservation.create(patient, schedule);
            entityManager.persist(reservation);

            hospitalId = hospital.getId();
            doctorUserId = doctorUser.getId();
            doctorId = doctor.getId();
            patientUserId = patientUser.getId();
            patientId = patient.getId();
            scheduleId = schedule.getId();
            reservationId = reservation.getId();
        });
    }

    @AfterEach
    void tearDown() {
        // 커밋 후 비동기로 진행되는 AI 분석이 끝난 뒤 정리해야 정리 중 분석 결과 저장과 충돌하지 않음
        await().atMost(WAIT_SECONDS, TimeUnit.SECONDS).until(() -> jdbcTemplate.queryForObject(
                "select count(*) from questionnaire_analyses a join questionnaires q on q.id = a.questionnaire_id"
                        + " where q.reservation_id = ? and a.status in ('PENDING', 'PROCESSING')",
                Integer.class, reservationId
        ) == 0);

        // 실제로 커밋된 데이터이므로 테스트마다 직접 정리
        String analysisIds = "select a.id from questionnaire_analyses a join questionnaires q on q.id = a.questionnaire_id where q.reservation_id = ?";
        jdbcTemplate.update("delete from questionnaire_analysis_key_findings where analysis_id in (" + analysisIds + ")", reservationId);
        jdbcTemplate.update("delete from questionnaire_analysis_risk_signals where analysis_id in (" + analysisIds + ")", reservationId);
        jdbcTemplate.update("delete from questionnaire_analysis_doctor_checkpoints where analysis_id in (" + analysisIds + ")", reservationId);
        jdbcTemplate.update("delete from questionnaire_analyses where questionnaire_id in (select id from questionnaires where reservation_id = ?)", reservationId);
        jdbcTemplate.update("delete from questionnaires where reservation_id = ?", reservationId);
        jdbcTemplate.update("delete from reservations where id = ?", reservationId);
        jdbcTemplate.update("delete from doctor_schedules where id = ?", scheduleId);
        jdbcTemplate.update("delete from doctors where id = ?", doctorId);
        jdbcTemplate.update("delete from patients where id = ?", patientId);
        jdbcTemplate.update("delete from hospitals where id = ?", hospitalId);
        jdbcTemplate.update("delete from users where id in (?, ?)", doctorUserId, patientUserId);
    }

    @Test
    void 같은_예약에_문진을_동시에_작성하면_한_건만_저장되고_나머지는_중복_오류가_된다() throws Exception {
        List<String> outcomes = createConcurrently();

        // 한 건만 성공하고 나머지는 모두 중복 문진 오류로 정상 응답(예상하지 못한 예외는 500으로 응답됨)
        assertThat(outcomes).filteredOn("SUCCESS"::equals).hasSize(1);
        assertThat(outcomes)
                .filteredOn(ErrorCode.QUESTIONNAIRE_ALREADY_EXISTS.name()::equals)
                .hasSize(REQUEST_COUNT - 1);

        Integer questionnaireCount = jdbcTemplate.queryForObject(
                "select count(*) from questionnaires where reservation_id = ?", Integer.class, reservationId
        );
        assertThat(questionnaireCount).isEqualTo(1);

        Integer analysisCount = jdbcTemplate.queryForObject(
                "select count(*) from questionnaire_analyses a join questionnaires q on q.id = a.questionnaire_id where q.reservation_id = ?",
                Integer.class, reservationId
        );
        assertThat(analysisCount).isEqualTo(1);
    }

    // 모든 요청을 준비시킨 뒤 동시에 출발시킴
    private List<String> createConcurrently() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(REQUEST_COUNT);
        CountDownLatch ready = new CountDownLatch(REQUEST_COUNT);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < REQUEST_COUNT; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return create();
                }));
            }

            ready.await();
            start.countDown();

            List<String> outcomes = new ArrayList<>();
            for (Future<String> future : futures) {
                outcomes.add(future.get(30, TimeUnit.SECONDS));
            }
            return outcomes;
        } finally {
            executor.shutdownNow();
        }
    }

    // 결과를 성공, ErrorCode 이름 또는 예상하지 못한 예외 클래스명으로 집계해 실패 시 원인을 바로 확인
    private String create() {
        try {
            questionnaireService.createQuestionnaire(patientUserId, createRequest());
            return "SUCCESS";
        } catch (BusinessException e) {
            return e.getErrorCode().name();
        } catch (RuntimeException e) {
            return e.getClass().getSimpleName();
        }
    }

    private QuestionnaireCreateRequest createRequest() {
        return new QuestionnaireCreateRequest(
                reservationId,
                "두통과 미열",
                LocalDateTime.now().minusDays(1),
                "어제부터 머리가 지끈거리고 미열이 있습니다.",
                5,
                new BigDecimal("37.6"),
                null,
                null,
                null,
                null,
                null
        );
    }
}
