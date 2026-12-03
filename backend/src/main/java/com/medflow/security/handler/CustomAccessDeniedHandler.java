package com.medflow.security.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medflow.common.exception.ErrorCode;
import com.medflow.common.response.ApiResponse;
import com.medflow.common.response.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import java.io.IOException;

// URL 단계 권한 검사(SecurityConfig)에서 거부된 요청을 @PreAuthorize 거부와 같은 형식(AUTH_006)으로 응답
@Component
@RequiredArgsConstructor
public class CustomAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;


    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException
    ) throws IOException {


        ErrorResponse error = ErrorResponse.builder()
                .code(ErrorCode.AUTH_FORBIDDEN.getCode())
                .message(ErrorCode.AUTH_FORBIDDEN.getMessage())
                .build();


        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType("application/json;charset=UTF-8");


        response.getWriter()
                .write(
                        objectMapper.writeValueAsString(
                                ApiResponse.fail(error)
                        )
                );
    }
}
