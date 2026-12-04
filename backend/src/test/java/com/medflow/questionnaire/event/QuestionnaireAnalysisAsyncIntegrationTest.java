package com.medflow.questionnaire.event;

import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorSchedule;
import com.medflow.hospital.entity.Hospital;
import com.medflow.patient.entity.Gender;
import com.medflow.patient.entity.Patient;
import com.medflow.questionnaire.analysis.AiQuestionnaireAnalyzer;
import com.medflow.questionnaire.dto.request.QuestionnaireCreateRequest;
import com.medflow.questionnaire.dto.response.QuestionnaireAnalysisResponse;
import com.medflow.questionnaire.entity.PriorityLevel;
import com.medflow.questionnaire.entity.QuestionnaireAnalysis;
import com.medflow.questionnaire.entity.QuestionnaireAnalysisStatus;
import com.medflow.questionnaire.repository.QuestionnaireAnalysisRepository;
import com.medflow.questionnaire.repository.QuestionnaireRepository;
import com.medflow.questionnaire.service.QuestionnaireAnalysisService;
import com.medflow.questionnaire.service.QuestionnaireService;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

// 문진 저장 → 커밋 후 이벤트 → @Async 분석 → 상태별 트랜잭션 저장 흐름을 실제 Spring 컨텍스트와 DB로 검증
@SpringBootTest
@ActiveProfiles("test")
class QuestionnaireAnalysisAsyncIntegrationTest {

    private static final long WAIT_SECONDS = 5;

    @Autowired
    private QuestionnaireService questionnaireService;

    @Autowired
    private QuestionnaireRepository questionnaireRepository;

    @Autowired
    private QuestionnaireAnalysisRepository questionnaireAnalysisRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // 실제 Gemini 대신 응답 시점과 결과를 테스트에서 제어
    @MockitoBean
    private AiQuestionnaireAnalyzer aiQuestionnaireAnalyzer;

    // 실제 동작은 유지하고 분석 호출 여부만 확인
    @MockitoSpyBean
    private QuestionnaireAnalysisService questionnaireAnalysisService;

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
            Hospital hospital = Hospital.create("비동기 테스트 병원", "서울시 강남구", "서울", "02-0000-0000");
            entityManager.persist(hospital);

            User doctorUser = User.create("async-doctor-" + suffix + "@test.com", "password", UserRole.DOCTOR);
            entityManager.persist(doctorUser);
            Doctor doctor = Doctor.create(doctorUser, hospital, "의사", "LICENSE-" + suffix);
            entityManager.persist(doctor);

            User patientUser = User.create("async-patient-" + suffix + "@test.com", "password", UserRole.PATIENT);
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
    void 문진_작성이_커밋된_뒤_분석이_전용_스레드에서_실행되어_결과가_저장된다() {
        // given
        AtomicReference<String> analysisThreadName = new AtomicReference<>();
        given(aiQuestionnaireAnalyzer.analyze(any())).willAnswer(invocation -> {
            analysisThreadName.set(Thread.currentThread().getName());
            return analysisResult();
        });

        // when
        Long questionnaireId = questionnaireService.createQuestionnaire(patientUserId, createRequest()).questionnaireId();

        // then
        await().atMost(WAIT_SECONDS, TimeUnit.SECONDS)
                .until(() -> statusOf(questionnaireId) == QuestionnaireAnalysisStatus.COMPLETED);

        assertThat(analysisThreadName.get())
                .startsWith("questionnaire-analysis-")
                .isNotEqualTo(Thread.currentThread().getName());

        List<String> keyFindings = transactionTemplate.execute(status -> List.copyOf(
                questionnaireAnalysisRepository.findByQuestionnaireId(questionnaireId).orElseThrow().getKeyFindings()
        ));
        assertThat(keyFindings).containsExactly("두통", "미열");
    }

    @Test
    void 문진_작성_응답은_분석이_끝나기_전에_반환되고_분석_중_상태가_바로_조회된다() throws InterruptedException {
        // given
        CountDownLatch releaseAnalysis = new CountDownLatch(1);
        given(aiQuestionnaireAnalyzer.analyze(any())).willAnswer(invocation -> {
            releaseAnalysis.await(WAIT_SECONDS, TimeUnit.SECONDS);   // Gemini 응답을 기다리는 상황
            return analysisResult();
        });

        // when
        Long questionnaireId = questionnaireService.createQuestionnaire(patientUserId, createRequest()).questionnaireId();

        // then
        // 응답이 돌아온 시점에는 분석이 아직 끝나지 않았다
        assertThat(statusOf(questionnaireId))
                .isIn(QuestionnaireAnalysisStatus.PENDING, QuestionnaireAnalysisStatus.PROCESSING);

        // 분석 시작 상태는 별도 트랜잭션으로 먼저 커밋되어 분석 중에도 조회된다
        await().atMost(WAIT_SECONDS, TimeUnit.SECONDS)
                .until(() -> statusOf(questionnaireId) == QuestionnaireAnalysisStatus.PROCESSING);

        releaseAnalysis.countDown();

        await().atMost(WAIT_SECONDS, TimeUnit.SECONDS)
                .until(() -> statusOf(questionnaireId) == QuestionnaireAnalysisStatus.COMPLETED);
    }

    @Test
    void 분석이_실패하면_실패_상태가_저장되고_문진은_유지된다() {
        // given
        given(aiQuestionnaireAnalyzer.analyze(any())).willThrow(new IllegalStateException("Gemini 호출 실패"));

        // when
        Long questionnaireId = questionnaireService.createQuestionnaire(patientUserId, createRequest()).questionnaireId();

        // then
        await().atMost(WAIT_SECONDS, TimeUnit.SECONDS)
                .until(() -> statusOf(questionnaireId) == QuestionnaireAnalysisStatus.FAILED);

        assertThat(questionnaireRepository.existsById(questionnaireId)).isTrue();
    }

    @Test
    void 문진_저장_트랜잭션이_롤백되면_분석이_시작되지_않는다() {
        // when
        transactionTemplate.executeWithoutResult(status -> {
            questionnaireService.createQuestionnaire(patientUserId, createRequest());
            status.setRollbackOnly();
        });

        // then
        verify(questionnaireAnalysisService, after(1000).never()).analyze(anyLong());
        assertThat(questionnaireRepository.existsByReservationId(reservationId)).isFalse();
    }

    private QuestionnaireAnalysisStatus statusOf(Long questionnaireId) {
        return questionnaireAnalysisRepository.findByQuestionnaireId(questionnaireId)
                .map(QuestionnaireAnalysis::getStatus)
                .orElseThrow();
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

    private QuestionnaireAnalysisResponse analysisResult() {
        return new QuestionnaireAnalysisResponse(
                "두통과 미열을 호소함",
                List.of("두통", "미열"),
                List.of(),
                List.of("체온 재확인"),
                PriorityLevel.NORMAL
        );
    }
}
