package com.medflow.user.dto.response;

import com.medflow.user.entity.UserRole;
import com.medflow.doctor.entity.DoctorStatus;
import com.medflow.doctor.entity.Doctor;
import com.medflow.patient.entity.Patient;
import com.medflow.user.entity.User;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되고, types에 null이 있는 필드만 null일 수 있음
@Schema(requiredProperties = {
        "id", "email", "role", "profileId", "profileStatus"
})
public record SignupResponse(
        Long id,
        String email,
        UserRole role,
        Long profileId,
        @Schema(types = {"string", "null"}) DoctorStatus profileStatus   // 환자 가입은 의사 승인 상태가 없어 null
) {
    public static SignupResponse from(User user, Patient patient) {
        return new SignupResponse(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                patient.getId(),
                null
        );
    }

    public static SignupResponse from(User user, Doctor doctor) {
        return new SignupResponse(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                doctor.getId(),
                doctor.getStatus()
        );
    }
}
