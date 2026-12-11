package com.medflow.doctor.controller;

import com.medflow.common.exception.GlobalExceptionHandler;
import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.service.AdminDoctorService;
import com.medflow.security.config.SecurityConfig;
import com.medflow.security.handler.CustomAccessDeniedHandler;
import com.medflow.security.handler.CustomAuthenticationEntryPoint;
import com.medflow.security.jwt.JwtTokenParser;
import com.medflow.security.principal.UserPrincipal;
import com.medflow.security.principal.UserPrincipalService;
import com.medflow.user.entity.User;
import com.medflow.user.entity.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.data.util.TypeInformation;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminDoctorController.class)
@ContextConfiguration(classes = {
        AdminDoctorController.class,
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        CustomAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class
})
class AdminDoctorControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean AdminDoctorService adminDoctorService;
    @MockitoBean JwtTokenParser jwtTokenParser;
    @MockitoBean UserPrincipalService userPrincipalService;

    @Test
    void 존재하지_않는_정렬_필드는_BadRequest를_반환한다() throws Exception {
        // given - Spring Data 메서드 쿼리가 정렬 필드를 찾지 못한 경우
        when(adminDoctorService.getDoctors(any(), any(Pageable.class)))
                .thenThrow(new PropertyReferenceException("foo", TypeInformation.of(Doctor.class), List.of()));

        // when & then
        mockMvc.perform(get("/api/v1/admin/doctors")
                        .with(user(userDetails(1L, UserRole.ADMIN)))
                        .param("sort", "foo"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.message").value("Invalid request parameter: sort"));
    }

    private UserPrincipal userDetails(Long userId, UserRole role) {
        User user = User.create(role.name().toLowerCase() + userId + "@test.com", "password", role);
        ReflectionTestUtils.setField(user, "id", userId);
        return UserPrincipal.from(user);
    }
}
