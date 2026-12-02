package com.medflow.common.config;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(GeminiProperties.class)
public class GeminiConfig {

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "ai.provider", havingValue = "gemini")
    public Client geminiClient(GeminiProperties properties) {

        if (properties.apiKey() == null || properties.apiKey().isBlank()) {
            throw new BusinessException(ErrorCode.GEMINI_API_KEY_NOT_CONFIGURED);
        }

        // SDK는 기본적으로 타임아웃 없이 최대 5회 재시도하므로, 호출 제한 시간과 시도 횟수를 직접 지정
        HttpOptions httpOptions = HttpOptions.builder()
                .timeout(properties.timeoutMillis())
                .retryOptions(HttpRetryOptions.builder()
                        .attempts(properties.retryAttempts()))
                .build();

        return Client.builder()
                .apiKey(properties.apiKey())
                .httpOptions(httpOptions)
                .build();
    }
}
