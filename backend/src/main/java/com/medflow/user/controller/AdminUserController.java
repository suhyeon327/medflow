package com.medflow.user.controller;

import com.medflow.common.response.ApiResponse;
import com.medflow.user.dto.response.AdminUserResponse;
import com.medflow.user.dto.response.AdminUserPageResponse;
import com.medflow.user.entity.UserRole;
import com.medflow.user.entity.UserStatus;
import com.medflow.user.service.AdminUserService;
import com.medflow.common.openapi.ApiErrorCodes;
import com.medflow.common.openapi.ApiSort;
import com.medflow.common.exception.ErrorCode;
import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/v1/admin/users")
@Tag(name = "관리자 회원 관리", description = "관리자의 회원 조회 API")
public class AdminUserController {

    private final AdminUserService adminUserService;

    // 단일 회원 조회
    @Operation(summary = "회원 상세 조회", description = "회원 ID로 회원 정보를 조회합니다.")
    @ApiErrorCodes({ErrorCode.USER_NOT_FOUND})
    @GetMapping("/{userId}")
    public ApiResponse<AdminUserResponse> getUser(
            @PathVariable Long userId
    ) {
        return ApiResponse.success(
                adminUserService.getUser(userId));
    }

    // 전체 회원 조회 및 필터링
    @Operation(summary = "회원 목록 조회", description = "회원 목록을 페이지 단위로 조회합니다. 역할과 상태로 필터링할 수 있으며 기본 정렬은 최근 가입순입니다.")
    @ApiSort(rejectsUnknownProperty = true, description = "User 엔티티 속성명으로 정렬합니다(형식: property,(asc|desc), 여러 개 지정 가능). 지정하지 않으면 createdAt,DESC입니다. 존재하지 않는 속성이면 400을 반환합니다.")
    @GetMapping
    public ApiResponse<AdminUserPageResponse> getUsers(
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) UserStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ApiResponse.success(
                adminUserService.getUsers(role, status, pageable));
    }
}
