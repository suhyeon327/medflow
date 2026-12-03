package com.medflow.questionnaire.controller;

import com.medflow.security.config.SecurityConfig;
import com.medflow.security.jwt.JwtTokenParser;
import com.medflow.security.principal.UserPrincipal;
import com.medflow.security.principal.UserPrincipalService;
import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.common.exception.GlobalExceptionHandler;
import com.medflow.security.handler.CustomAccessDeniedHandler;
import com.medflow.security.handler.CustomAuthenticationEntryPoint;
import com.medflow.questionnaire.dto.response.DoctorQuestionnaireAnalysisResponse;
import com.medflow.questionnaire.dto.response.QuestionnaireAnalysisDetailResponse;
import com.medflow.questionnaire.dto.response.QuestionnaireResponse;
import com.medflow.questionnaire.entity.PriorityLevel;
import com.medflow.questionnaire.entity.QuestionnaireAnalysisStatus;
import com.medflow.questionnaire.service.DoctorQuestionnairesService;
import com.medflow.questionnaire.service.QuestionnaireAnalysisService;
import com.medflow.questionnaire.service.QuestionnaireService;
import com.medflow.user.entity.User;
import com.medflow.user.entity.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.time.LocalDateTime;
import java.util.stream.Stream;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({QuestionnaireController.class, DoctorQuestionnairesController.class})
@ContextConfiguration(classes = {
        QuestionnaireController.class,
        DoctorQuestionnairesController.class,
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        CustomAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class
})
class QuestionnaireControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private QuestionnaireService questionnaireService;

    @MockitoBean
    private QuestionnaireAnalysisService questionnaireAnalysisService;

    @MockitoBean
    private DoctorQuestionnairesService doctorQuestionnairesService;

    @MockitoBean
    private JwtTokenParser jwtTokenParser;

    @MockitoBean
    private UserPrincipalService userPrincipalService;

    @Test
    void patientQuestionnaireApiReturnsNotFoundForUnknownQuestionnaireId() throws Exception {
        when(questionnaireService.getQuestionnaire(1L, 999L))
                .thenThrow(new BusinessException(ErrorCode.QUESTIONNAIRE_NOT_FOUND));

        mockMvc.perform(get("/api/v1/questionnaires/{questionnaireId}", 999L)
                        .with(user(userDetails(1L, UserRole.PATIENT))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("QUESTIONNAIRE_005"));

        verify(questionnaireService).getQuestionnaire(1L, 999L);
    }

    @Test
    void patientCannotCreateQuestionnaireAfterAppointmentStart() throws Exception {
        when(questionnaireService.createQuestionnaire(eq(1L), any()))
                .thenThrow(new BusinessException(ErrorCode.QUESTIONNAIRE_UPDATE_AFTER_START));

        mockMvc.perform(post("/api/v1/questionnaires")
                        .with(user(userDetails(1L, UserRole.PATIENT)))
                        .contentType("application/json")
                        .content("""
                                {
                                  "reservationId": 10,
                                  "chiefComplaint": "복통",
                                  "symptomStartedAt": "2026-07-29T09:30:00",
                                  "symptomDescription": "배가 아픕니다.",
                                  "painLevel": 5
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("QUESTIONNAIRE_006"));

        verify(questionnaireService).createQuestionnaire(eq(1L), any());
    }

    @Test
    void patientCanCreateQuestionnaireWithCreatedStatusAndLocation() throws Exception {
        when(questionnaireService.createQuestionnaire(eq(1L), any()))
                .thenReturn(new QuestionnaireResponse(
                        20L,
                        10L,
                        1L,
                        "복통",
                        LocalDateTime.of(2026, 9, 17, 9, 0),
                        "배가 아픕니다.",
                        5,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        LocalDateTime.of(2026, 9, 17, 10, 0)
                ));

        mockMvc.perform(post("/api/v1/questionnaires")
                        .with(user(userDetails(1L, UserRole.PATIENT)))
                        .contentType("application/json")
                        .content("""
                                {
                                  "reservationId": 10,
                                  "chiefComplaint": "복통",
                                  "symptomStartedAt": "2026-09-17T09:00:00",
                                  "symptomDescription": "배가 아픕니다.",
                                  "painLevel": 5
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/questionnaires/20"))
                .andExpect(jsonPath("$.data.questionnaireId").value(20L));
    }

    @Test
    void patientCanAccessOwnQuestionnaireAnalysisApi() throws Exception {
        when(questionnaireAnalysisService.getAnalysis(1L, 20L))
                .thenReturn(new QuestionnaireAnalysisDetailResponse(
                        30L, 20L, "요약", List.of(), List.of(), List.of(),
                        PriorityLevel.NORMAL, QuestionnaireAnalysisStatus.COMPLETED
                ));

        mockMvc.perform(get("/api/v1/questionnaires/{questionnaireId}/analysis", 20L)
                        .with(user(userDetails(1L, UserRole.PATIENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.questionnaireId").value(20L));

        verify(questionnaireAnalysisService).getAnalysis(1L, 20L);
    }

    @Test
    void doctorCanAccessAssignedQuestionnaireAnalysisApi() throws Exception {
        when(doctorQuestionnairesService.getQuestionnaireAnalysis(2L, 20L))
                .thenReturn(new DoctorQuestionnaireAnalysisResponse(
                        30L, 20L, 10L, "요약", List.of(), List.of(), List.of(),
                        PriorityLevel.NORMAL, QuestionnaireAnalysisStatus.COMPLETED
                ));

        mockMvc.perform(get("/api/v1/doctors/questionnaires/{questionnaireId}/analysis", 20L)
                        .with(user(userDetails(2L, UserRole.DOCTOR))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.questionnaireId").value(20L));

        verify(doctorQuestionnairesService).getQuestionnaireAnalysis(2L, 20L);
    }

    @ParameterizedTest
    @MethodSource("forbiddenRoleRequests")
    void questionnaireApisRejectOtherRoles(String path, UserRole role) throws Exception {
        mockMvc.perform(get(path).with(user(userDetails(10L, role))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @ParameterizedTest
    @MethodSource("questionnaireApiPaths")
    void questionnaireApisRequireAuthentication(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    private static Stream<Arguments> forbiddenRoleRequests() {
        return Stream.of(
                Arguments.of("/api/v1/questionnaires/20", UserRole.DOCTOR),
                Arguments.of("/api/v1/questionnaires/20", UserRole.ADMIN),
                Arguments.of("/api/v1/questionnaires/20/analysis", UserRole.DOCTOR),
                Arguments.of("/api/v1/questionnaires/20/analysis", UserRole.ADMIN),
                Arguments.of("/api/v1/doctors/questionnaires/20/analysis", UserRole.PATIENT),
                Arguments.of("/api/v1/doctors/questionnaires/20/analysis", UserRole.ADMIN)
        );
    }

    private static Stream<String> questionnaireApiPaths() {
        return Stream.of(
                "/api/v1/questionnaires/20",
                "/api/v1/questionnaires/20/analysis",
                "/api/v1/doctors/questionnaires/20/analysis"
        );
    }

    private UserPrincipal userDetails(Long userId, UserRole role) {
        User user = User.create(role.name().toLowerCase() + userId + "@test.com", "password", role);
        ReflectionTestUtils.setField(user, "id", userId);
        return UserPrincipal.from(user);
    }
}
