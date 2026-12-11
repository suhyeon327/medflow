package com.medflow.common.openapi;

import com.medflow.common.exception.ErrorCode;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// API에서 실제로 발생할 수 있는 비즈니스 예외(ErrorCode)를 OpenAPI 오류 응답으로 문서화
// 상태 코드와 메시지는 ErrorCode에서 가져오므로 문서와 실제 응답이 같은 값을 사용함
// 요청값 검증(400), 인증(401), @PreAuthorize 권한(403), Content-Type(415) 오류는 SwaggerConfig에서 코드 구조를 보고 자동으로 추가함
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ApiErrorCodes {

    ErrorCode[] value();
}
