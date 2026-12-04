package com.medflow.doctor.service;

import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.doctor.dto.request.DoctorScheduleCreateRequest;
import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.repository.DoctorScheduleRepository;
import com.medflow.hospital.entity.Hospital;
import com.medflow.user.entity.User;
import com.medflow.user.entity.UserRole;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

// 같은 의사의 겹치는 스케줄 생성 요청이 동시에 들어와도 하나만 저장되는지 실제 DB로 검증
@SpringBootTest
@ActiveProfiles("test")
class DoctorScheduleConcurrencyIntegrationTest {

    private static final long BARRIER_WAIT_SECONDS = 2;

    @Autowired
    private DoctorService doctorService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // 실제 동작은 유지하고, 겹침 검사 직후 두 요청이 서로를 기다리도록 제어
    @MockitoSpyBean
    private DoctorScheduleRepository doctorScheduleRepository;

    private Long hospitalId;
    private Long doctorUserId;
    private Long doctorId;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        transactionTemplate.executeWithoutResult(status -> {
            Hospital hospital = Hospital.create("동시성 테스트 병원", "서울시 강남구", "서울", "02-0000-0000");
            entityManager.persist(hospital);

            User doctorUser = User.create("concurrency-doctor-" + suffix + "@test.com", "password", UserRole.DOCTOR);
            entityManager.persist(doctorUser);
            Doctor doctor = Doctor.create(doctorUser, hospital, "의사", "LICENSE-" + suffix);
            doctor.approve();
            entityManager.persist(doctor);

            hospitalId = hospital.getId();
            doctorUserId = doctorUser.getId();
            doctorId = doctor.getId();
        });
    }

    @AfterEach
    void tearDown() {
        // 실제로 커밋된 데이터이므로 테스트마다 직접 정리
        jdbcTemplate.update("delete from doctor_schedules where doctor_id = ?", doctorId);
        jdbcTemplate.update("delete from doctors where id = ?", doctorId);
        jdbcTemplate.update("delete from users where id = ?", doctorUserId);
        jdbcTemplate.update("delete from hospitals where id = ?", hospitalId);
    }

    @Test
    void 시작_시각이_다른_겹치는_요청이_동시에_들어오면_하나만_저장된다() throws Exception {
        // 두 요청이 모두 겹침 검사를 마친 뒤 저장하도록 맞춰 경쟁 조건을 재현
        CyclicBarrier afterOverlapCheck = new CyclicBarrier(2);
        // 리포지토리는 인터페이스 프록시라 callRealMethod를 쓸 수 없어, 같은 EntityManager로 만든 실제 리포지토리에 위임
        DoctorScheduleRepository realRepository = new JpaRepositoryFactory(entityManager)
                .getRepository(DoctorScheduleRepository.class);
        doAnswer(invocation -> {
            Object result = invocation.getMethod().invoke(realRepository, invocation.getArguments());
            awaitQuietly(afterOverlapCheck);
            return result;
        }).when(doctorScheduleRepository).existsOverlappingSchedule(any(), any(), any(), any());

        LocalDate date = LocalDate.now().plusDays(7);
        // 09:00~10:00와 09:30~10:30은 09:30 슬롯이 겹침
        DoctorScheduleCreateRequest first =
                new DoctorScheduleCreateRequest(date, LocalTime.of(9, 0), LocalTime.of(10, 0));
        DoctorScheduleCreateRequest second =
                new DoctorScheduleCreateRequest(date, LocalTime.of(9, 30), LocalTime.of(10, 30));

        List<Outcome> outcomes = runConcurrently(
                () -> create(first),
                () -> create(second)
        );

        assertThat(outcomes).containsExactlyInAnyOrder(Outcome.SUCCESS, Outcome.SCHEDULE_NOT_AVAILABLE);
        Integer savedCount = jdbcTemplate.queryForObject(
                "select count(*) from doctor_schedules where doctor_id = ?", Integer.class, doctorId
        );
        // 먼저 처리된 요청의 슬롯 2개만 저장
        assertThat(savedCount).isEqualTo(2);
    }

    private Outcome create(DoctorScheduleCreateRequest request) {
        try {
            doctorService.createDoctorSchedules(doctorUserId, request);
            return Outcome.SUCCESS;
        } catch (BusinessException e) {
            if (e.getErrorCode() == ErrorCode.SCHEDULE_NOT_AVAILABLE) {
                return Outcome.SCHEDULE_NOT_AVAILABLE;
            }
            throw e;
        }
    }

    @SafeVarargs
    private List<Outcome> runConcurrently(Callable<Outcome>... tasks) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(tasks.length);
        CountDownLatch ready = new CountDownLatch(tasks.length);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Outcome>> futures = java.util.Arrays.stream(tasks)
                    .map(task -> executor.submit(() -> {
                        ready.countDown();
                        start.await();
                        return task.call();
                    }))
                    .toList();

            ready.await();
            start.countDown();

            return futures.stream().map(future -> {
                try {
                    return future.get(10, TimeUnit.SECONDS);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }).toList();
        } finally {
            executor.shutdownNow();
        }
    }

    // 다른 요청이 락 대기로 도착하지 못하면 일정 시간 뒤 그대로 진행
    private void awaitQuietly(CyclicBarrier barrier) throws InterruptedException {
        try {
            barrier.await(BARRIER_WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (BrokenBarrierException | TimeoutException ignored) {
        }
    }

    private enum Outcome {
        SUCCESS,
        SCHEDULE_NOT_AVAILABLE
    }
}
