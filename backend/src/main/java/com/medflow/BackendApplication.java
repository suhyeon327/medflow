package com.medflow;

import org.springframework.boot.SpringApplication;
import com.medflow.common.config.ClockConfig;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@SpringBootApplication
@EnableJpaAuditing(dateTimeProviderRef = "auditingDateTimeProvider")   // Auditing 기능 활성화
@Import(ClockConfig.class)   // JPA 테스트 슬라이스에서도 Auditing 시각 기준을 사용하도록 등록
public class BackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(BackendApplication.class, args);
	}

}
