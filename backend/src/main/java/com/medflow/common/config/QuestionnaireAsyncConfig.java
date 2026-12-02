package com.medflow.common.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
@EnableConfigurationProperties(QuestionnaireAsyncProperties.class)
public class QuestionnaireAsyncConfig {

    @Bean(name = "questionnaireAnalysisExecutor")
    public Executor questionnaireAnalysisExecutor(QuestionnaireAsyncProperties properties) {

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();

        // 크기 근거는 application.yml의 questionnaire.analysis.executor 설정 주석 참고
        executor.setCorePoolSize(properties.corePoolSize());   // 기본 분석 스레드 수
        executor.setMaxPoolSize(properties.maxPoolSize());   // 대기열이 가득 찼을 때 늘릴 수 있는 최대 스레드 수
        executor.setQueueCapacity(properties.queueCapacity());   // 바로 처리하지 못한 분석 작업 최대 대기 수
        executor.setThreadNamePrefix("questionnaire-analysis-");   // 로그에서 분석 스레드를 쉽게 구분

        executor.initialize();

        return executor;
    }
}
