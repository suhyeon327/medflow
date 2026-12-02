package com.medflow.common.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

// 설정 누락이나 오타로 0이 들어가면 서버 시작 시점에 바로 실패하도록 검증
@Validated
@ConfigurationProperties(prefix = "questionnaire.analysis.executor")
public record QuestionnaireAsyncProperties(
        @Positive int corePoolSize,   // 기본 분석 스레드 수
        @Positive int maxPoolSize,   // 대기열이 가득 찼을 때 늘릴 수 있는 최대 분석 스레드 수
        @Positive int queueCapacity   // 바로 처리하지 못한 분석 작업의 최대 대기 수
) {
}
