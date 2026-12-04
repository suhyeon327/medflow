package com.medflow.user.controller;

import com.medflow.common.response.ApiResponse;
import com.medflow.security.principal.UserPrincipal;
import com.medflow.user.dto.request.SignupRequest;
import com.medflow.user.dto.request.WithdrawRequest;
import com.medflow.user.dto.response.SignupResponse;
import com.medflow.user.dto.response.WithdrawResponse;
import com.medflow.user.service.UserService;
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
public class UserController {

    private final UserService userService;

    // 회원가입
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
