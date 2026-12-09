package com.medflow.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)   // 널 값의 속성은 포함하지 않음
public record ApiResponse<T> (
        // 항상 포함되는 필드만 필수로 표시 (data는 성공 시, error는 실패 시에만 포함)
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
        T data,
        ErrorResponse error,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDateTime timestamp
) {

    // 성공
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(
                true,
                data,
                null,
                LocalDateTime.now()
        );
    }

    // 실패
    public static <T> ApiResponse<T> fail(ErrorResponse error) {
        return new ApiResponse<>(
                false,
                null,
                error,
                LocalDateTime.now()
        );
    }
}