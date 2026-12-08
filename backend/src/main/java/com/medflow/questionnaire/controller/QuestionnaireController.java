package com.medflow.questionnaire.controller;

import com.medflow.security.principal.UserPrincipal;
import com.medflow.common.response.ApiResponse;
import com.medflow.questionnaire.dto.request.QuestionnaireCreateRequest;
import com.medflow.questionnaire.dto.request.QuestionnaireUpdateRequest;
import com.medflow.questionnaire.dto.response.QuestionnaireDetailResponse;
import com.medflow.questionnaire.dto.response.QuestionnaireAnalysisDetailResponse;
import com.medflow.questionnaire.dto.response.QuestionnaireResponse;
import com.medflow.questionnaire.dto.response.QuestionnaireUpdateResponse;
import com.medflow.questionnaire.service.QuestionnaireService;
import com.medflow.questionnaire.service.QuestionnaireAnalysisService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('PATIENT')")
@RequestMapping("/api/v1/questionnaires")
@Tag(name = "환자 문진", description = "환자의 문진 작성, 조회, 수정 및 AI 분석 결과 조회 API")
public class QuestionnaireController {

    private final QuestionnaireService questionnaireService;
    private final QuestionnaireAnalysisService questionnaireAnalysisService;

    // 예약 기반 문진 작성
    @Operation(summary = "문진 작성", description = "본인 예약의 진료 시작 전에 문진을 작성합니다. 예약당 한 번만 작성할 수 있고 취소·완료된 예약은 제외됩니다. AI 분석은 저장 후 비동기로 진행됩니다.")
    @PostMapping
    public ResponseEntity<ApiResponse<QuestionnaireResponse>> createQuestionnaire(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody QuestionnaireCreateRequest request
    ) {
        QuestionnaireResponse response = questionnaireService.createQuestionnaire(
                userPrincipal.getUserId(),
                request
        );

        return ResponseEntity
                .created(URI.create("/api/v1/questionnaires/" + response.questionnaireId()))
                .body(ApiResponse.success(response));
    }

    // 문진 단건 조회
    @Operation(summary = "문진 상세 조회", description = "본인 예약에 작성한 문진 내용을 조회합니다.")
    @GetMapping("/{questionnaireId}")
    public ApiResponse<QuestionnaireDetailResponse> getQuestionnaire(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long questionnaireId
    ) {
        return ApiResponse.success(
                questionnaireService.getQuestionnaire(userPrincipal.getUserId(), questionnaireId)
        );
    }

    // 예약 문진 수정
    @Operation(summary = "문진 수정", description = "진료 시작 전, 취소·완료되지 않은 본인 예약의 문진을 수정합니다. 기존 분석 결과는 초기화되고 AI 분석이 다시 비동기로 진행됩니다.")
    @PutMapping("/{questionnaireId}")
    public ApiResponse<QuestionnaireUpdateResponse> updateQuestionnaire(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long questionnaireId,
            @Valid @RequestBody QuestionnaireUpdateRequest request
    ) {
        return ApiResponse.success(
                questionnaireService.updateQuestionnaire(userPrincipal.getUserId(), questionnaireId, request)
        );
    }

    // AI 문진 분석 결과 조회
    @Operation(summary = "문진 AI 분석 결과 조회", description = "본인 문진의 AI 분석 상태와 결과를 조회합니다.")
    @GetMapping("/{questionnaireId}/analysis")
    public ApiResponse<QuestionnaireAnalysisDetailResponse> getQuestionnaireAnalysis(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long questionnaireId
    ) {
        return ApiResponse.success(
                questionnaireAnalysisService.getAnalysis(userPrincipal.getUserId(), questionnaireId)
        );
    }
}
