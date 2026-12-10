package com.medflow.user.controller;

import com.medflow.security.config.SecurityConfig;
import com.medflow.security.jwt.JwtTokenParser;
import com.medflow.security.principal.UserPrincipal;
import com.medflow.security.principal.UserPrincipalService;
import com.medflow.common.exception.GlobalExceptionHandler;
import com.medflow.security.handler.CustomAccessDeniedHandler;
import com.medflow.security.handler.CustomAuthenticationEntryPoint;
import com.medflow.user.dto.response.AdminUserPageResponse;
import com.medflow.user.dto.response.AdminUserResponse;
import com.medflow.user.entity.User;
import com.medflow.user.entity.UserRole;
import com.medflow.user.entity.UserStatus;
import com.medflow.user.service.AdminUserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.hibernate.query.sqm.UnknownPathException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.data.util.TypeInformation;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminUserController.class)
@ContextConfiguration(classes = {
        AdminUserController.class,
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        CustomAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class
})
class AdminUserControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean AdminUserService adminUserService;
    @MockitoBean JwtTokenParser jwtTokenParser;
    @MockitoBean UserPrincipalService userPrincipalService;

    @Test
    void 관리자는_사용자_단건을_조회할_수_있다() throws Exception {
        // given
        when(adminUserService.getUser(10L)).thenReturn(userResponse());

        // when & then
        mockMvc.perform(get("/api/v1/admin/users/{userId}", 10L)
                        .with(user(userDetails(1L, UserRole.ADMIN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(10L))
                .andExpect(jsonPath("$.data.email").value("patient@test.com"));

        verify(adminUserService).getUser(10L);
    }

    @Test
    void 관리자는_역할과_상태로_사용자를_페이징_조회할_수_있다() throws Exception {
        // given
        when(adminUserService.getUsers(eq(UserRole.PATIENT), eq(UserStatus.ACTIVE), any(Pageable.class)))
                .thenReturn(new AdminUserPageResponse(List.of(userResponse()), 1, 5, 6, 2));

        // when & then
        mockMvc.perform(get("/api/v1/admin/users")
                        .with(user(userDetails(1L, UserRole.ADMIN)))
                        .param("role", "PATIENT")
                        .param("status", "ACTIVE")
                        .param("page", "1")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(5))
                .andExpect(jsonPath("$.data.totalElements").value(6));

        verify(adminUserService).getUsers(
                eq(UserRole.PATIENT),
                eq(UserStatus.ACTIVE),
                org.mockito.ArgumentMatchers.argThat(pageable ->
                        pageable.getPageNumber() == 1 && pageable.getPageSize() == 5)
        );
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"PATIENT", "DOCTOR"})
    void 관리자가_아닌_사용자는_관리자_사용자_API에_접근할_수_없다(UserRole role) throws Exception {
        // when & then
        mockMvc.perform(get("/api/v1/admin/users")
                        .with(user(userDetails(2L, role))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_006"));
    }

    @Test
    void 인증되지_않은_사용자는_관리자_사용자_API에_접근할_수_없다() throws Exception {
        // when & then
        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_007"));
    }

    @Test
    void 지원하지_않는_역할_필터는_BadRequest를_반환한다() throws Exception {
        // when & then
        mockMvc.perform(get("/api/v1/admin/users")
                        .with(user(userDetails(1L, UserRole.ADMIN)))
                        .param("role", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 숫자가_아닌_사용자_ID는_BadRequest를_반환한다() throws Exception {
        // when & then
        mockMvc.perform(get("/api/v1/admin/users/not-number")
                        .with(user(userDetails(1L, UserRole.ADMIN))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 존재하지_않는_정렬_필드는_BadRequest를_반환한다() throws Exception {
        // given - Spring Data 메서드 쿼리가 정렬 필드를 찾지 못한 경우
        when(adminUserService.getUsers(any(), any(), any(Pageable.class)))
                .thenThrow(new PropertyReferenceException("foo", TypeInformation.of(User.class), List.of()));

        // when & then
        mockMvc.perform(get("/api/v1/admin/users")
                        .with(user(userDetails(1L, UserRole.ADMIN)))
                        .param("sort", "foo"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.message").value("Invalid request parameter: sort"));
    }

    @Test
    void Query_쿼리의_존재하지_않는_정렬_필드는_BadRequest를_반환한다() throws Exception {
        // given - @Query 쿼리에 덧붙인 정렬 필드를 Hibernate가 찾지 못한 경우
        when(adminUserService.getUsers(any(), any(), any(Pageable.class)))
                .thenThrow(new InvalidDataAccessApiUsageException(
                        "invalid sort", new IllegalArgumentException(
                                new UnknownPathException("Could not resolve attribute 'foo'"))));

        // when & then
        mockMvc.perform(get("/api/v1/admin/users")
                        .with(user(userDetails(1L, UserRole.ADMIN)))
                        .param("sort", "foo"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.message").value("Invalid request parameter: sort"));
    }

    @Test
    void 정렬_오류가_아닌_데이터_접근_오류는_서버_오류를_반환한다() throws Exception {
        // given
        when(adminUserService.getUsers(any(), any(), any(Pageable.class)))
                .thenThrow(new InvalidDataAccessApiUsageException("other error"));

        // when & then
        mockMvc.perform(get("/api/v1/admin/users")
                        .with(user(userDetails(1L, UserRole.ADMIN))))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("INTERNAL_SERVER_ERROR"));
    }

    @Test
    void 지원하지_않는_HTTP_메서드는_MethodNotAllowed를_반환한다() throws Exception {
        // when & then
        mockMvc.perform(delete("/api/v1/admin/users/{userId}", 10L)
                        .with(user(userDetails(1L, UserRole.ADMIN))))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", "GET"))
                .andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"));
    }

    private AdminUserResponse userResponse() {
        return new AdminUserResponse(
                10L, "patient@test.com", UserRole.PATIENT, UserStatus.ACTIVE,
                null, null, null
        );
    }

    private UserPrincipal userDetails(Long userId, UserRole role) {
        User user = User.create(role.name().toLowerCase() + userId + "@test.com", "password", role);
        ReflectionTestUtils.setField(user, "id", userId);
        return UserPrincipal.from(user);
    }
}
