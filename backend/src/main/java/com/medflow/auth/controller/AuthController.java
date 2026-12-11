package com.medflow.auth.controller;

import com.medflow.auth.dto.request.LoginRequest;
import com.medflow.auth.dto.request.LogoutRequest;
import com.medflow.auth.dto.request.ReissueRequest;
import com.medflow.auth.dto.response.TokenResponse;
import com.medflow.auth.service.AuthService;
import com.medflow.common.response.ApiResponse;
import com.medflow.security.principal.UserPrincipal;
import com.medflow.common.openapi.ApiErrorCodes;
import com.medflow.common.exception.ErrorCode;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "인증", description = "로그인, 토큰 재발급, 로그아웃 API")
public class AuthController {

    private final AuthService authenticationService;

    // 로그인
    @Operation(summary = "로그인", description = "이메일과 비밀번호를 확인한 뒤 Access Token과 Refresh Token을 발급합니다.")
    @SecurityRequirements
    @ApiErrorCodes({ErrorCode.INVALID_CREDENTIALS})
    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(
            @RequestBody @Valid LoginRequest request
    ) {
        return ApiResponse.success(
                authenticationService.login(request)
        );
    }

    // Refresh Token 재발급
    @Operation(summary = "토큰 재발급", description = "저장된 유효한 Refresh Token을 확인해 Access Token과 Refresh Token을 새로 발급합니다.")
    @SecurityRequirements
    @ApiErrorCodes({ErrorCode.INVALID_CREDENTIALS})
    @PostMapping("/reissue")
    public ApiResponse<TokenResponse> reissue(
            @RequestBody @Valid ReissueRequest request
    ) {
        return ApiResponse.success(
                authenticationService.reissue(request)
        );
    }

    // 로그아웃
    @Operation(summary = "로그아웃", description = "본인의 Refresh Token을 삭제해 이후 재발급을 막습니다. 저장되어 있지 않은 토큰이면 별도 처리 없이 성공합니다.")
    @ApiErrorCodes({ErrorCode.AUTH_FORBIDDEN})
    @PostMapping("/logout")
    public ApiResponse<Void> logout(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody @Valid LogoutRequest request
    ) {
        authenticationService.logout(userPrincipal.getUserId(), request);
        return ApiResponse.success(null);
    }
}
