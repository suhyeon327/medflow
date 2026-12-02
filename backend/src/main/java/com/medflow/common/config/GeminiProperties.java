package com.medflow.common.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

// 타임아웃과 시도 횟수가 누락되면 SDK 기본값(타임아웃 없음, 5회 재시도)으로 동작하므로 서버 시작 시점에 검증
@Validated
@ConfigurationProperties(prefix = "gemini")
public record GeminiProperties(
        String apiKey,
        String model,
        @NotNull @Positive Integer timeoutMillis,   // 재시도를 포함한 Gemini 호출 제한 시간 (밀리초)
        @NotNull @Positive Integer retryAttempts   // 첫 호출을 포함한 총 시도 횟수
) {
}
