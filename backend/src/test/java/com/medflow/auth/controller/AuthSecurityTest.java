package com.medflow.auth.controller;

import com.medflow.auth.service.AuthService;
import com.medflow.common.exception.GlobalExceptionHandler;
import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.security.config.SecurityConfig;
import com.medflow.security.handler.CustomAccessDeniedHandler;
import com.medflow.security.handler.CustomAuthenticationEntryPoint;
import com.medflow.security.jwt.JwtTokenParser;
import com.medflow.security.principal.UserPrincipal;
import com.medflow.security.principal.UserPrincipalService;
import com.medflow.user.controller.UserController;
import com.medflow.user.service.UserService;
import com.medflow.user.entity.User;
import com.medflow.user.entity.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.stream.Stream;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AuthController.class, UserController.class, AuthSecurityTest.RoleProtectedController.class, AuthSecurityTest.AdminWithoutPreAuthorizeController.class})
@ContextConfiguration(classes = {
        AuthController.class,
        UserController.class,
        AuthSecurityTest.RoleProtectedController.class,
        AuthSecurityTest.AdminWithoutPreAuthorizeController.class,
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        CustomAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class
})
class AuthSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authenticationService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtTokenParser jwtTokenParser;

    @MockitoBean
    private UserPrincipalService userPrincipalService;

    @Test
    void protectedApiRejectsUnauthenticatedUser() throws Exception {
        mockMvc.perform(delete("/api/v1/users/me")
                        .contentType("application/json")
                        .content("{\"password\":\"password123!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("AUTH_007"));
    }

    // 회원가입(POST /api/v1/users)은 로그인 없이 호출할 수 있어야 한다
    @Test
    void unauthenticatedUserCanSignup() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .contentType("application/json")
                        .content("""
                                {"email":"patient@example.com","password":"password123!","role":"PATIENT",
                                 "patient":{"name":"홍길동","birth":"2000-01-01","gender":"MALE","phone":"01012345678"}}
                                """))
                .andExpect(status().isCreated());

        verify(userService).signup(org.mockito.ArgumentMatchers.argThat(
                request -> request.email().equals("patient@example.com")
        ));
    }

    @Test
    void authenticatedUserCanWithdraw() throws Exception {
        mockMvc.perform(delete("/api/v1/users/me")
                        .with(user(userDetails(1L, UserRole.PATIENT)))
                        .contentType("application/json")
                        .content("{\"password\":\"password123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(userService).withdraw(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.argThat(
                request -> request.password().equals("password123!")
        ));
    }

    @Test
    void authenticatedUserCanLogout() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout")
                        .with(user(userDetails(1L, UserRole.PATIENT)))
                        .contentType("application/json")
                        .content("{\"refreshToken\":\"refresh-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(authenticationService).logout(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.argThat(
                request -> request.refreshToken().equals("refresh-token")
        ));
    }

    @Test
    void logoutWithAnotherUsersRefreshTokenReturnsForbidden() throws Exception {
        doThrow(new BusinessException(ErrorCode.AUTH_FORBIDDEN)).when(authenticationService).logout(
                org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.any()
        );

        mockMvc.perform(post("/api/v1/auth/logout")
                        .with(user(userDetails(1L, UserRole.PATIENT)))
                        .contentType("application/json")
                        .content("{\"refreshToken\":\"another-users-token\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("AUTH_006"));
    }

    @ParameterizedTest
    @MethodSource("allowedRoleRequests")
    void roleProtectedApisAllowMatchingRole(String path, UserRole role) throws Exception {
        mockMvc.perform(get(path).with(user(userDetails(10L, role))))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @MethodSource("forbiddenRoleRequests")
    void roleProtectedApisRejectOtherRoles(String path, UserRole role) throws Exception {
        mockMvc.perform(get(path).with(user(userDetails(10L, role))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_006"));
    }

    // @PreAuthorize가 빠진 관리자 API도 URL 단계 규칙으로 막히는지 확인
    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"PATIENT", "DOCTOR"})
    void adminUrlRejectsNonAdminEvenWithoutPreAuthorize(UserRole role) throws Exception {
        mockMvc.perform(get("/api/v1/admin/test-without-pre-authorize")
                        .with(user(userDetails(10L, role))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("AUTH_006"));
    }

    @Test
    void adminUrlAllowsAdminWithoutPreAuthorize() throws Exception {
        mockMvc.perform(get("/api/v1/admin/test-without-pre-authorize")
                        .with(user(userDetails(10L, UserRole.ADMIN))))
                .andExpect(status().isOk());
    }

    private static Stream<Arguments> allowedRoleRequests() {
        return Stream.of(
                Arguments.of("/test/security/patient", UserRole.PATIENT),
                Arguments.of("/test/security/doctor", UserRole.DOCTOR),
                Arguments.of("/test/security/admin", UserRole.ADMIN)
        );
    }

    private static Stream<Arguments> forbiddenRoleRequests() {
        return Stream.of(
                Arguments.of("/test/security/patient", UserRole.DOCTOR),
                Arguments.of("/test/security/patient", UserRole.ADMIN),
                Arguments.of("/test/security/doctor", UserRole.PATIENT),
                Arguments.of("/test/security/doctor", UserRole.ADMIN),
                Arguments.of("/test/security/admin", UserRole.PATIENT),
                Arguments.of("/test/security/admin", UserRole.DOCTOR)
        );
    }

    private UserPrincipal userDetails(Long userId, UserRole role) {
        User user = User.create(role.name().toLowerCase() + userId + "@test.com", "password", role);
        ReflectionTestUtils.setField(user, "id", userId);
        return UserPrincipal.from(user);
    }

    @RestController
    @RequestMapping("/test/security")
    static class RoleProtectedController {

        @GetMapping("/patient")
        @PreAuthorize("hasRole('PATIENT')")
        String patient() {
            return "patient";
        }

        @GetMapping("/doctor")
        @PreAuthorize("hasRole('DOCTOR')")
        String doctor() {
            return "doctor";
        }

        @GetMapping("/admin")
        @PreAuthorize("hasRole('ADMIN')")
        String admin() {
            return "admin";
        }
    }

    // @PreAuthorize를 일부러 붙이지 않은 테스트 전용 관리자 컨트롤러
    @RestController
    @RequestMapping("/api/v1/admin/test-without-pre-authorize")
    static class AdminWithoutPreAuthorizeController {

        @GetMapping
        String admin() {
            return "admin";
        }
    }
}
