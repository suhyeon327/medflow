package com.medflow.user.service;

import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.hospital.entity.Hospital;
import com.medflow.patient.entity.Gender;
import com.medflow.user.dto.request.DoctorSignupRequest;
import com.medflow.user.dto.request.PatientSignupRequest;
import com.medflow.user.dto.request.SignupRequest;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

// 같은 이메일·면허번호로 동시에 가입해도 한 건만 가입되고 나머지는 중복 오류(409)로 응답하는지 실제 DB로 검증
@SpringBootTest
@ActiveProfiles("test")
class SignupConcurrencyIntegrationTest {

    // 커넥션 풀 기본 크기(10) 안에서 모든 요청이 동시에 실행되도록 설정
    private static final int REQUEST_COUNT = 10;

    @Autowired
    private UserService userService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String emailPrefix;
    private Long hospitalId;

    @BeforeEach
    void setUp() {
        emailPrefix = "signup-race-" + UUID.randomUUID().toString().substring(0, 8);

        transactionTemplate.executeWithoutResult(status -> {
            Hospital hospital = Hospital.create("가입 동시성 테스트 병원", "서울시 강남구", "서울", "02-0000-0000");
            entityManager.persist(hospital);
            hospitalId = hospital.getId();
        });
    }

    @AfterEach
    void tearDown() {
        // 실제로 커밋된 데이터이므로 테스트마다 직접 정리
        String emailPattern = emailPrefix + "%";
        jdbcTemplate.update(
                "delete from patients where user_id in (select id from users where email like ?)", emailPattern);
        jdbcTemplate.update(
                "delete from doctors where user_id in (select id from users where email like ?)", emailPattern);
        jdbcTemplate.update("delete from users where email like ?", emailPattern);
        jdbcTemplate.update("delete from hospitals where id = ?", hospitalId);
    }

    @Test
    void 같은_이메일로_동시에_가입하면_한_건만_가입되고_나머지는_이메일_중복_오류가_발생한다() throws Exception {
        String email = emailPrefix + "@test.com";

        List<Outcome> outcomes = signupConcurrently(index -> patientSignupRequest(email, index));

        assertThat(outcomes)
                .filteredOn(outcome -> outcome == Outcome.SUCCESS).hasSize(1);
        assertThat(outcomes)
                .filteredOn(outcome -> outcome == Outcome.EMAIL_ALREADY_EXISTS).hasSize(REQUEST_COUNT - 1);

        Integer userCount = jdbcTemplate.queryForObject(
                "select count(*) from users where email = ?", Integer.class, email);
        assertThat(userCount).isEqualTo(1);

        Integer patientCount = jdbcTemplate.queryForObject(
                "select count(*) from patients where user_id in (select id from users where email = ?)",
                Integer.class, email);
        assertThat(patientCount).isEqualTo(1);
    }

    @Test
    void 같은_면허번호로_동시에_가입하면_한_건만_가입되고_실패한_요청의_계정은_롤백된다() throws Exception {
        String licenseNumber = "RACE-" + emailPrefix.substring(emailPrefix.length() - 8);

        List<Outcome> outcomes = signupConcurrently(index -> doctorSignupRequest(
                emailPrefix + "-" + index + "@test.com", licenseNumber));

        assertThat(outcomes)
                .filteredOn(outcome -> outcome == Outcome.SUCCESS).hasSize(1);
        assertThat(outcomes)
                .filteredOn(outcome -> outcome == Outcome.DOCTOR_ALREADY_EXISTS).hasSize(REQUEST_COUNT - 1);

        Integer doctorCount = jdbcTemplate.queryForObject(
                "select count(*) from doctors where license_number = ?", Integer.class, licenseNumber);
        assertThat(doctorCount).isEqualTo(1);

        // 의사 저장에 실패한 요청은 먼저 저장한 User도 함께 롤백되어야 한다
        Integer userCount = jdbcTemplate.queryForObject(
                "select count(*) from users where email like ?", Integer.class, emailPrefix + "%");
        assertThat(userCount).isEqualTo(1);
    }

    // 모든 요청을 준비시킨 뒤 동시에 출발시킴
    private List<Outcome> signupConcurrently(RequestFactory requestFactory) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(REQUEST_COUNT);
        CountDownLatch ready = new CountDownLatch(REQUEST_COUNT);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Outcome>> futures = IntStream.range(0, REQUEST_COUNT)
                    .mapToObj(index -> executor.submit((Callable<Outcome>) () -> {
                        SignupRequest request = requestFactory.create(index);
                        ready.countDown();
                        start.await();
                        return signup(request);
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

    private Outcome signup(SignupRequest request) {
        try {
            userService.signup(request);
            return Outcome.SUCCESS;
        } catch (BusinessException e) {
            if (e.getErrorCode() == ErrorCode.EMAIL_ALREADY_EXISTS) {
                return Outcome.EMAIL_ALREADY_EXISTS;
            }
            if (e.getErrorCode() == ErrorCode.DOCTOR_ALREADY_EXISTS) {
                return Outcome.DOCTOR_ALREADY_EXISTS;
            }
            return Outcome.UNEXPECTED_ERROR;
        } catch (RuntimeException e) {
            // 데드락 등 예상하지 못한 예외도 결과로 집계해 전체 분포를 확인
            return Outcome.UNEXPECTED_ERROR;
        }
    }

    private SignupRequest patientSignupRequest(String email, int index) {
        return new SignupRequest(
                email,
                "password123!",
                UserRole.PATIENT,
                new PatientSignupRequest("환자" + index, LocalDate.of(1990, 1, 1), Gender.MALE, "010-0000-000" + index),
                null
        );
    }

    private SignupRequest doctorSignupRequest(String email, String licenseNumber) {
        return new SignupRequest(
                email,
                "password123!",
                UserRole.DOCTOR,
                null,
                new DoctorSignupRequest(hospitalId, "의사", licenseNumber, "내과")
        );
    }

    @FunctionalInterface
    private interface RequestFactory {
        SignupRequest create(int index);
    }

    private enum Outcome {
        SUCCESS,
        EMAIL_ALREADY_EXISTS,
        DOCTOR_ALREADY_EXISTS,
        UNEXPECTED_ERROR
    }
}
