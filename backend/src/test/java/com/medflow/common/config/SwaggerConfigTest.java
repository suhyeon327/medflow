package com.medflow.common.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 생성된 OpenAPI 문서에 실제 동작(500 응답, 성공 응답의 data, 필드별 검증 메시지)이 반영되는지 검증
// @AutoConfigureMockMvc를 쓰면 다른 @SpringBootTest와 컨텍스트 캐시 키가 달라져 컨텍스트가 하나 더 생기므로
// 같은 설정의 컨텍스트를 재사용하고 MockMvc는 직접 생성
@SpringBootTest
@ActiveProfiles("test")
class SwaggerConfigTest {

    private static final String QUESTIONNAIRE_CREATE = "$.paths['/api/v1/questionnaires'].post";
    private static final String QUESTIONNAIRE_CREATE_400 =
            QUESTIONNAIRE_CREATE + ".responses['400'].content['application/json'].examples";

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    private ResultActions apiDocs() throws Exception {
        return mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
    }

    @Test
    void 모든_API에_처리하지_못한_서버_오류_500_응답이_문서화된다() throws Exception {
        apiDocs()
                .andExpect(jsonPath(QUESTIONNAIRE_CREATE + ".responses['500'].description")
                        .value("오류 코드: INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath(QUESTIONNAIRE_CREATE
                        + ".responses['500'].content['application/json'].examples.INTERNAL_SERVER_ERROR.value.error.message")
                        .value("서버 오류가 발생했습니다."))
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.responses['500']").exists());
    }

    @Test
    void 성공_응답의_data는_필수이고_Void_응답에는_data가_없다() throws Exception {
        apiDocs()
                .andExpect(jsonPath("$.components.schemas.ApiResponseQuestionnaireResponse.required", hasItem("data")))
                .andExpect(jsonPath("$.components.schemas.ApiResponseVoid.properties.data").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.ApiResponseVoid.required", not(hasItem("data"))));
    }

    @Test
    void 요청_DTO의_모든_제약_조건_메시지가_400_예시로_문서화된다() throws Exception {
        apiDocs()
                .andExpect(jsonPath(QUESTIONNAIRE_CREATE_400 + ".VALIDATION_ERROR_reservationId_NotNull.value.error.message")
                        .value("예약 ID는 필수입니다."))
                .andExpect(jsonPath(QUESTIONNAIRE_CREATE_400 + ".VALIDATION_ERROR_chiefComplaint_Size.value.error.message")
                        .value("주 증상은 200자 이하여야 합니다."))
                .andExpect(jsonPath(QUESTIONNAIRE_CREATE_400 + ".VALIDATION_ERROR_painLevel_Max.value.error.message")
                        .value("통증 정도는 10 이하여야 합니다."))
                .andExpect(jsonPath(QUESTIONNAIRE_CREATE_400 + ".VALIDATION_ERROR_temperature_Digits.value.error.message")
                        .value("체온은 30.0~45.0 사이에서 소수점 첫째 자리까지 입력할 수 있습니다."))
                .andExpect(jsonPath(QUESTIONNAIRE_CREATE_400 + ".VALIDATION_ERROR_additionalNote_Size.value.error.message")
                        .value("추가 전달사항은 10000자 이하여야 합니다."))
                .andExpect(jsonPath(QUESTIONNAIRE_CREATE_400 + ".INVALID_BODY").exists());
    }

    @Test
    void 메시지를_지정하지_않은_제약_조건과_중첩_DTO의_제약_조건도_문서화된다() throws Exception {
        apiDocs()
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.responses['400'].content['application/json']"
                        + ".examples.VALIDATION_ERROR_password_Size.value.error.message")
                        .value("크기가 8에서 20 사이여야 합니다"))
                .andExpect(jsonPath("$.paths['/api/v1/users'].post.responses['400'].content['application/json']"
                        + ".examples['VALIDATION_ERROR_patient.name_NotBlank']").exists());
    }
}
