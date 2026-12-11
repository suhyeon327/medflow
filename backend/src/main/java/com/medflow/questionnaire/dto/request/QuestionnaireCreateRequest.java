package com.medflow.questionnaire.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record QuestionnaireCreateRequest(
        @NotNull(message = "예약 ID는 필수입니다.")
        Long reservationId,

        @NotBlank(message = "주 증상은 필수입니다.")
        @Size(max = 200, message = "주 증상은 200자 이하여야 합니다.")
        String chiefComplaint,

        @NotNull(message = "증상 시작 시점은 필수입니다.")
        LocalDateTime symptomStartedAt,

        @NotBlank(message = "증상 상세 설명은 필수입니다.")
        @Size(max = 10000, message = "증상 상세 설명은 10000자 이하여야 합니다.")
        String symptomDescription,

        @Min(value = 0, message = "통증 정도는 0 이상이어야 합니다.")
        @Max(value = 10, message = "통증 정도는 10 이하여야 합니다.")
        @Schema(types = {"integer", "null"}) Integer painLevel,

        // 컬럼이 DECIMAL(4,1)이라 범위를 넘는 값은 DB 오류(500)가 되므로 요청 단계에서 400으로 거부
        // 소수점 둘째 자리 이하는 저장 시 반올림되어 입력값과 달라지므로 컬럼 scale(1)과 같게 제한
        @DecimalMin(value = "30.0", message = "체온은 30.0 이상이어야 합니다.")
        @DecimalMax(value = "45.0", message = "체온은 45.0 이하여야 합니다.")
        @Digits(integer = 2, fraction = 1, message = "체온은 30.0~45.0 사이에서 소수점 첫째 자리까지 입력할 수 있습니다.")
        @Schema(types = {"number", "null"}) BigDecimal temperature,

        @Size(max = 10000, message = "동반 증상은 10000자 이하여야 합니다.")
        @Schema(types = {"string", "null"}) String associatedSymptoms,

        @Size(max = 10000, message = "기저질환은 10000자 이하여야 합니다.")
        @Schema(types = {"string", "null"}) String medicalHistory,

        @Size(max = 10000, message = "복용 중인 약은 10000자 이하여야 합니다.")
        @Schema(types = {"string", "null"}) String medications,

        @Size(max = 10000, message = "알레르기는 10000자 이하여야 합니다.")
        @Schema(types = {"string", "null"}) String allergies,

        @Size(max = 10000, message = "추가 전달사항은 10000자 이하여야 합니다.")
        @Schema(types = {"string", "null"}) String additionalNote
) {
}
