package com.medflow.common.entity;

import com.medflow.user.entity.User;
import com.medflow.user.entity.UserRole;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

// createdAt, updatedAt이 서버 시간이 아닌 Clock Bean 기준으로 저장되는지 실제 DB로 검증
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BaseEntityAuditingTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    // 실제 현재 시각과 겹치지 않도록 먼 미래의 시각을 사용
    private static final Instant CREATED_INSTANT = Instant.parse("2030-01-01T00:00:00Z");
    private static final Instant UPDATED_INSTANT = Instant.parse("2030-01-02T03:30:00Z");

    @MockitoBean
    private Clock clock;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 저장과_수정_시각은_Clock_기준으로_기록된다() {
        when(clock.getZone()).thenReturn(SEOUL);

        // 저장 시각
        when(clock.instant()).thenReturn(CREATED_INSTANT);
        User user = User.create("auditing@test.com", "password", UserRole.PATIENT);
        entityManager.persist(user);
        entityManager.flush();

        // 수정 시각
        when(clock.instant()).thenReturn(UPDATED_INSTANT);
        user.withdraw(LocalDateTime.now(clock));
        entityManager.flush();
        entityManager.clear();

        // DB에 저장된 값을 다시 조회해 확인 (UTC 00:00 -> 서울 09:00)
        User saved = entityManager.find(User.class, user.getId());
        assertThat(saved.getCreatedAt()).isEqualTo(LocalDateTime.of(2030, 1, 1, 9, 0));
        assertThat(saved.getUpdatedAt()).isEqualTo(LocalDateTime.of(2030, 1, 2, 12, 30));
    }
}
