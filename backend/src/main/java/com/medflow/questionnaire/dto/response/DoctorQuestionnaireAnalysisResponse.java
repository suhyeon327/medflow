package com.medflow.questionnaire.dto.response;

import com.medflow.questionnaire.entity.PriorityLevel;
import com.medflow.questionnaire.entity.QuestionnaireAnalysis;
import com.medflow.questionnaire.entity.QuestionnaireAnalysisStatus;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되고, types에 null이 있는 필드만 null일 수 있음
@Schema(requiredProperties = {
        "analysisId", "questionnaireId", "reservationId", "summary", "keyFindings",
        "riskSignals", "doctorCheckpoints", "priorityLevel", "status"
})
public record DoctorQuestionnaireAnalysisResponse(
        Long analysisId,
        Long questionnaireId,
        Long reservationId,
        @Schema(types = {"string", "null"}) String summary,   // 분석 대기·실패 상태에서는 null
        List<String> keyFindings,
        List<String> riskSignals,
        List<String> doctorCheckpoints,
        @Schema(types = {"string", "null"}) PriorityLevel priorityLevel,   // 분석 대기·실패 상태에서는 null
        QuestionnaireAnalysisStatus status
) {
    public static DoctorQuestionnaireAnalysisResponse from(QuestionnaireAnalysis analysis) {
        return new DoctorQuestionnaireAnalysisResponse(
                analysis.getId(),
                analysis.getQuestionnaire().getId(),
                analysis.getQuestionnaire().getReservation().getId(),
                analysis.getSummary(),
                List.copyOf(analysis.getKeyFindings()),
                List.copyOf(analysis.getRiskSignals()),
                List.copyOf(analysis.getDoctorCheckpoints()),
                analysis.getPriorityLevel(),
                analysis.getStatus()
        );
    }
}
