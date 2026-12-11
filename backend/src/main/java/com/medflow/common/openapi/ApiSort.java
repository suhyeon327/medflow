package com.medflow.common.openapi;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Pageable의 sort 파라미터를 실제 정렬 처리 방식대로 OpenAPI에 문서화
// 정렬 처리는 Repository 구현(Spring Data 쿼리, QueryDSL)마다 달라 코드 구조만으로 알 수 없으므로 API별로 명시함
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ApiSort {

    // sort 파라미터 설명 (지원 속성, 기본 정렬, 무시되는 경우 등)
    String description();

    // 존재하지 않는 속성을 지정하면 400(VALIDATION_ERROR, "Invalid request parameter: sort")으로 응답하는지 여부
    // Spring Data JPA 쿼리에 Pageable 정렬이 그대로 전달되는 API만 true
    boolean rejectsUnknownProperty();
}
