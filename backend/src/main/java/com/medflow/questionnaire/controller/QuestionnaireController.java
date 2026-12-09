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
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
    // 실제 응답(201, Location 헤더)과 GlobalExceptionHandler·Security 핸들러가 반환하는 오류 응답을 문서화
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201",
                    description = "문진 작성 성공",
                    headers = @Header(
                            name = HttpHeaders.LOCATION,
                            description = "생성된 문진 리소스 URI",
                            schema = @Schema(type = "string", example = "/api/v1/questionnaires/{questionnaireId}")
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "요청값 검증 실패(VALIDATION_ERROR) 또는 요청 본문 형식 오류",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ApiResponse.class),
                            examples = {
                                    @ExampleObject(name = "VALIDATION_ERROR", value = "{\"success\":false,\"error\":{\"code\":\"VALIDATION_ERROR\",\"message\":\"주 증상은 필수입니다.\"},\"timestamp\":\"2026-12-09T10:00:00\"}"),
                                    @ExampleObject(name = "INVALID_BODY", value = "{\"success\":false,\"error\":{\"code\":\"VALIDATION_ERROR\",\"message\":\"요청 본문 형식이 올바르지 않습니다.\"},\"timestamp\":\"2026-12-09T10:00:00\"}")
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "인증되지 않은 요청(토큰 없음·무효·만료 또는 비활성 회원)",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ApiResponse.class),
                            examples = @ExampleObject(name = "AUTH_007", value = "{\"success\":false,\"error\":{\"code\":\"AUTH_007\",\"message\":\"인증이 필요합니다.\"},\"timestamp\":\"2026-12-09T10:00:00\"}")
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "환자 권한이 없거나 본인 예약이 아닌 경우",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ApiResponse.class),
                            examples = {
                                    @ExampleObject(name = "AUTH_006", value = "{\"success\":false,\"error\":{\"code\":\"AUTH_006\",\"message\":\"접근 권한이 없습니다.\"},\"timestamp\":\"2026-12-09T10:00:00\"}"),
                                    @ExampleObject(name = "QUESTIONNAIRE_002", value = "{\"success\":false,\"error\":{\"code\":\"QUESTIONNAIRE_002\",\"message\":\"본인의 예약에만 문진을 작성할 수 있습니다.\"},\"timestamp\":\"2026-12-09T10:00:00\"}")
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "환자 정보 또는 예약을 찾을 수 없는 경우",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ApiResponse.class),
                            examples = {
                                    @ExampleObject(name = "PATIENT_001", value = "{\"success\":false,\"error\":{\"code\":\"PATIENT_001\",\"message\":\"환자를 찾을 수 없습니다.\"},\"timestamp\":\"2026-12-09T10:00:00\"}"),
                                    @ExampleObject(name = "RESERVATION_005", value = "{\"success\":false,\"error\":{\"code\":\"RESERVATION_005\",\"message\":\"예약을 찾을 수 없습니다.\"},\"timestamp\":\"2026-12-09T10:00:00\"}")
                            }
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "409",
                    description = "이미 문진이 작성된 예약이거나 취소·완료·진료 시작된 예약인 경우",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ApiResponse.class),
                            examples = {
                                    @ExampleObject(name = "QUESTIONNAIRE_001", value = "{\"success\":false,\"error\":{\"code\":\"QUESTIONNAIRE_001\",\"message\":\"해당 예약에 이미 문진이 작성되었습니다.\"},\"timestamp\":\"2026-12-09T10:00:00\"}"),
                                    @ExampleObject(name = "QUESTIONNAIRE_003", value = "{\"success\":false,\"error\":{\"code\":\"QUESTIONNAIRE_003\",\"message\":\"취소된 예약에는 문진을 작성할 수 없습니다.\"},\"timestamp\":\"2026-12-09T10:00:00\"}"),
                                    @ExampleObject(name = "QUESTIONNAIRE_004", value = "{\"success\":false,\"error\":{\"code\":\"QUESTIONNAIRE_004\",\"message\":\"진료가 완료된 예약에는 문진을 작성할 수 없습니다.\"},\"timestamp\":\"2026-12-09T10:00:00\"}"),
                                    @ExampleObject(name = "QUESTIONNAIRE_006", value = "{\"success\":false,\"error\":{\"code\":\"QUESTIONNAIRE_006\",\"message\":\"진료가 시작된 예약의 문진은 작성하거나 수정할 수 없습니다.\"},\"timestamp\":\"2026-12-09T10:00:00\"}")
                            }
                    )
            )
    })
    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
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
