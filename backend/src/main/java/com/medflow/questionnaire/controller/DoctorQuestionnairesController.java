package com.medflow.questionnaire.controller;

import com.medflow.security.principal.UserPrincipal;
import com.medflow.common.response.ApiResponse;
import com.medflow.questionnaire.dto.response.DoctorQuestionnaireAnalysisResponse;
import com.medflow.questionnaire.service.DoctorQuestionnairesService;
import com.medflow.common.openapi.ApiErrorCodes;
import com.medflow.common.exception.ErrorCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('DOCTOR')")
@RequestMapping("/api/v1/doctors/questionnaires")
@Tag(name = "의사 문진", description = "담당 의사의 문진 AI 분석 결과 조회 API")
public class DoctorQuestionnairesController {

    private final DoctorQuestionnairesService doctorQuestionnairesService;

    // 의사 담당 문진의 AI 분석 결과 조회
    @Operation(summary = "담당 문진 AI 분석 결과 조회", description = "로그인한 의사의 예약에 연결된 문진의 AI 분석 결과를 조회합니다.")
    @ApiErrorCodes({ErrorCode.DOCTOR_NOT_FOUND, ErrorCode.QUESTIONNAIRE_NOT_FOUND, ErrorCode.QUESTIONNAIRE_RESERVATION_FORBIDDEN, ErrorCode.QUESTIONNAIRE_ANALYSIS_NOT_FOUND})
    @GetMapping("/{questionnaireId}/analysis")
    public ApiResponse<DoctorQuestionnaireAnalysisResponse> getQuestionnaireAnalysis(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long questionnaireId
    ) {
        return ApiResponse.success(
                doctorQuestionnairesService.getQuestionnaireAnalysis(
                        userPrincipal.getUserId(),
                        questionnaireId
                )
        );
    }
}
