package com.medflow.user.controller;

import com.medflow.common.response.ApiResponse;
import com.medflow.security.principal.UserPrincipal;
import com.medflow.user.dto.request.SignupRequest;
import com.medflow.user.dto.request.WithdrawRequest;
import com.medflow.user.dto.response.SignupResponse;
import com.medflow.user.dto.response.WithdrawResponse;
import com.medflow.user.service.UserService;
import com.medflow.common.openapi.ApiErrorCodes;
import com.medflow.common.exception.ErrorCode;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "회원", description = "회원가입 및 회원 탈퇴 API")
public class UserController {

    private final UserService userService;

    // 회원가입
    @Operation(summary = "회원가입", description = "환자 또는 의사 계정과 프로필을 함께 생성합니다. 의사 계정은 승인 대기 상태로 등록됩니다.")
    @SecurityRequirements
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "회원가입 성공")
    @ApiErrorCodes({ErrorCode.INVALID_SIGNUP_ROLE, ErrorCode.INVALID_SIGNUP_PROFILE, ErrorCode.EMAIL_ALREADY_EXISTS, ErrorCode.HOSPITAL_NOT_FOUND, ErrorCode.DOCTOR_ALREADY_EXISTS})
    @PostMapping
    public ResponseEntity<ApiResponse<SignupResponse>> signup(
            @RequestBody @Valid SignupRequest request
    ) {
        SignupResponse response = userService.signup(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(response));
    }

    // 회원 탈퇴
    @Operation(summary = "회원 탈퇴", description = "비밀번호를 확인한 뒤 계정과 환자·의사 프로필을 탈퇴 처리하고 모든 Refresh Token을 삭제합니다.")
    @ApiErrorCodes({ErrorCode.INVALID_PASSWORD})
    @DeleteMapping("/me")
    public ApiResponse<WithdrawResponse> withdraw(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody @Valid WithdrawRequest request
    ) {
        return ApiResponse.success(
                userService.withdraw(userPrincipal.getUserId(), request)
        );
    }
}
