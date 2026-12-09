package com.medflow.user.dto.request;

import com.medflow.user.entity.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;

public record SignupRequest(

        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "올바른 이메일 형식이 아닙니다.")
        @Size(max = 100)
        String email,

        @NotBlank(message = "비밀번호는 8~20자입니다.")
        @Size(min = 8, max = 20)
        String password,

        // UserService에서 PATIENT, DOCTOR 외의 값은 INVALID_SIGNUP_ROLE(400)로 거부함
        @NotNull(message = "회원 유형을 선택해주세요.")
        @Schema(allowableValues = {"PATIENT", "DOCTOR"})
        UserRole role,

        // role이 PATIENT이면 필수이고 doctor는 보내지 않아야 함 (위반 시 INVALID_SIGNUP_PROFILE)
        @Valid
        @Schema(description = "환자 정보. role이 PATIENT일 때 필수이며, DOCTOR일 때는 보내지 않아야 합니다.")
        PatientSignupRequest patient,

        // role이 DOCTOR이면 필수이고 patient는 보내지 않아야 함 (위반 시 INVALID_SIGNUP_PROFILE)
        @Valid
        @Schema(description = "의사 정보. role이 DOCTOR일 때 필수이며, PATIENT일 때는 보내지 않아야 합니다.")
        DoctorSignupRequest doctor
) {
}
