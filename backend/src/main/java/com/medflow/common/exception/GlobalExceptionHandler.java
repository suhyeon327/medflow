package com.medflow.common.exception;

import com.medflow.common.response.ApiResponse;
import com.medflow.common.response.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.query.sqm.UnknownPathException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Method Security(@PreAuthorize) 권한 부족 예외 처리
    @ExceptionHandler(AuthorizationDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAuthorizationDeniedException(
            AuthorizationDeniedException e
    ) {

        ErrorResponse error = ErrorResponse.builder()
                .code(ErrorCode.AUTH_FORBIDDEN.getCode())
                .message(ErrorCode.AUTH_FORBIDDEN.getMessage())
                .build();

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.fail(error));
    }

    // 비즈니스 예외 처리 - Service 계층에서 의도적으로 발생시키는 예외 처리
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException e) {

        ErrorResponse error = ErrorResponse.builder()
                .code(e.getErrorCode().getCode())
                .message(e.getErrorCode().getMessage())
                .build();

        return ResponseEntity
                .status(e.getErrorCode().getStatus())
                .body(ApiResponse.fail(error));
    }

    // @Valid 검증 실패 예외 처리
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {

        ErrorResponse error = ErrorResponse.builder()
                .code("VALIDATION_ERROR")
                .message(e.getBindingResult().getAllErrors().get(0).getDefaultMessage())
                .build();

        return ResponseEntity
                .badRequest()
                .body(ApiResponse.fail(error));
    }

    // JSON 형식 또는 Enum 값이 올바르지 않은 경우
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleHttpMessageNotReadableException(
            HttpMessageNotReadableException e
    ) {
        ErrorResponse error = ErrorResponse.builder()
                .code("VALIDATION_ERROR")
                .message("요청 본문 형식이 올바르지 않습니다.")
                .build();

        return ResponseEntity
                .badRequest()
                .body(ApiResponse.fail(error));
    }

    // 요청 파라미터의 타입이 잘못 들어왔을 때
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodArgumentTypeMismatchException(
            MethodArgumentTypeMismatchException e
    ) {

        ErrorResponse error = ErrorResponse.builder()
                .code("VALIDATION_ERROR")
                .message("Invalid request parameter: " + e.getName())
                .build();

        return ResponseEntity
                .badRequest()
                .body(ApiResponse.fail(error));
    }

    // 정렬 조건(sort)에 존재하지 않는 필드를 지정한 경우 (Spring Data 메서드 쿼리)
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ApiResponse<Void>> handlePropertyReferenceException(
            PropertyReferenceException e
    ) {
        return invalidSortResponse();
    }

    // 정렬 조건(sort)에 존재하지 않는 필드를 지정한 경우 (@Query 쿼리)
    // 그 외의 데이터 접근 오류는 기존과 같이 서버 오류로 처리한다
    @ExceptionHandler(InvalidDataAccessApiUsageException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidDataAccessApiUsageException(
            InvalidDataAccessApiUsageException e
    ) {
        // JPA가 IllegalArgumentException으로 한 번 더 감싸므로 원인 체인 전체에서 확인한다
        if (e.contains(UnknownPathException.class)) {
            return invalidSortResponse();
        }

        return handleException(e);
    }

    // 지원하지 않는 HTTP Method로 요청한 경우
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleHttpRequestMethodNotSupportedException(
            HttpRequestMethodNotSupportedException e
    ) {

        ErrorResponse error = ErrorResponse.builder()
                .code("METHOD_NOT_ALLOWED")
                .message("지원하지 않는 HTTP 메서드입니다.")
                .build();

        // 허용되는 메서드를 Allow 헤더로 함께 알려준다
        return ResponseEntity
                .status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(e.getHeaders())
                .body(ApiResponse.fail(error));
    }

    // 지원하지 않는 Content-Type으로 요청한 경우
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleHttpMediaTypeNotSupportedException(
            HttpMediaTypeNotSupportedException e
    ) {

        ErrorResponse error = ErrorResponse.builder()
                .code("UNSUPPORTED_MEDIA_TYPE")
                .message("지원하지 않는 Content-Type입니다.")
                .build();

        // 허용되는 Content-Type을 Accept 헤더로 함께 알려준다
        return ResponseEntity
                .status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .headers(e.getHeaders())
                .body(ApiResponse.fail(error));
    }

    // 모든 예외 처리
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleException(Exception e) {

        ErrorResponse error = ErrorResponse.builder()
                .code("INTERNAL_SERVER_ERROR")
                .message("서버 오류가 발생했습니다.")
                .build();

        return ResponseEntity
                .internalServerError()
                .body(ApiResponse.fail(error));
    }

    // 잘못된 정렬 조건 응답 - 요청 파라미터 타입 오류와 같은 형식으로 응답
    private ResponseEntity<ApiResponse<Void>> invalidSortResponse() {

        ErrorResponse error = ErrorResponse.builder()
                .code("VALIDATION_ERROR")
                .message("Invalid request parameter: sort")
                .build();

        return ResponseEntity
                .badRequest()
                .body(ApiResponse.fail(error));
    }
}
