package com.medflow.questionnaire.dto.response;

import com.medflow.questionnaire.entity.Questionnaire;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되고, 선택 입력 필드만 null일 수 있음
@Schema(requiredProperties = {
        "questionnaireId", "reservationId", "patientId", "chiefComplaint", "symptomStartedAt",
        "symptomDescription", "painLevel", "temperature", "associatedSymptoms", "medicalHistory",
        "medications", "allergies", "additionalNote", "createdAt"
})
public record QuestionnaireResponse(
        Long questionnaireId,
        Long reservationId,
        Long patientId,
        String chiefComplaint,
        LocalDateTime symptomStartedAt,
        String symptomDescription,
        @Schema(types = {"integer", "null"}) Integer painLevel,
        @Schema(types = {"number", "null"}) BigDecimal temperature,
        @Schema(types = {"string", "null"}) String associatedSymptoms,
        @Schema(types = {"string", "null"}) String medicalHistory,
        @Schema(types = {"string", "null"}) String medications,
        @Schema(types = {"string", "null"}) String allergies,
        @Schema(types = {"string", "null"}) String additionalNote,
        LocalDateTime createdAt
) {
    public static QuestionnaireResponse from(Questionnaire questionnaire) {
        return new QuestionnaireResponse(
                questionnaire.getId(),
                questionnaire.getReservation().getId(),
                questionnaire.getReservation().getPatient().getId(),
                questionnaire.getChiefComplaint(),
                questionnaire.getSymptomStartedAt(),
                questionnaire.getSymptomDescription(),
                questionnaire.getPainLevel(),
                questionnaire.getTemperature(),
                questionnaire.getAssociatedSymptoms(),
                questionnaire.getMedicalHistory(),
                questionnaire.getMedications(),
                questionnaire.getAllergies(),
                questionnaire.getAdditionalNote(),
                questionnaire.getCreatedAt()
        );
    }
}
