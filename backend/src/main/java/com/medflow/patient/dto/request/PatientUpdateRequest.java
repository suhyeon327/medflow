package com.medflow.patient.dto.request;

import com.medflow.patient.entity.Gender;
import com.medflow.patient.entity.Patient;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PatientUpdateRequest(

    @NotBlank(message = "이름은 필수입니다.")
    @Size(max = 50, message = "이름은 50자 이하여야 합니다.")
    String name,

    @NotNull(message = "생년월일은 필수입니다.")
    LocalDate birth,

    @NotNull(message = "성별은 필수입니다.")
    Gender gender,

    // 회원가입과 같은 규칙 - 하이픈은 선택이며 저장 시 숫자만 남긴다
    @NotBlank
    @Pattern(
            regexp = Patient.PHONE_REGEXP,
            message = "전화번호 형식이 올바르지 않습니다."
    )
    String phone
) {
}
