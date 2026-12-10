package com.medflow.user.controller;

import com.medflow.common.exception.GlobalExceptionHandler;
import com.medflow.user.dto.response.SignupResponse;
import com.medflow.user.service.UserService;
import com.medflow.user.entity.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserControllerTest {

    private UserService userService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new UserController(userService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void signup_withPatientInformation_returnsSuccess() throws Exception {
        when(userService.signup(any())).thenReturn(
                new SignupResponse(1L, "patient@example.com", UserRole.PATIENT, 10L, null)
        );

        mockMvc.perform(post("/api/v1/users")
                        .contentType("application/json")
                        .content("""
                                {
                                  "email": "patient@example.com",
                                  "password": "password123!",
                                  "role": "PATIENT",
                                  "patient": {
                                    "name": "홍길동",
                                    "birth": "1999-05-20",
                                    "gender": "MALE",
                                    "phone": "010-1234-5678"
                                  }
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value("patient@example.com"))
                .andExpect(jsonPath("$.data.profileId").value(10L));
    }

    @Test
    void signup_withInvalidNestedPatientInformation_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .contentType("application/json")
                        .content("""
                                {
                                  "email": "patient@example.com",
                                  "password": "password123!",
                                  "role": "PATIENT",
                                  "patient": {
                                    "birth": "1999-05-20",
                                    "gender": "MALE",
                                    "phone": "010-1234-5678"
                                  }
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void signup_withUndefinedRole_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .contentType("application/json")
                        .content("""
                                {
                                  "email": "user@example.com",
                                  "password": "password123!",
                                  "role": "UNKNOWN"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void signup_withUnsupportedContentType_returnsUnsupportedMediaType() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .contentType("text/plain")
                        .content("email=user@example.com"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }
}
