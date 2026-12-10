package com.medflow.patient.dto.response;

import com.medflow.patient.entity.Gender;
import com.medflow.patient.entity.Patient;

import java.time.LocalDate;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되며 null이 되지 않음
@Schema(requiredProperties = {
        "id", "name", "birth", "gender", "phone"
})
public record PatientResponse(
        Long id,
        String name,
        LocalDate birth,
        Gender gender,
        String phone
) {

    public static PatientResponse from(Patient patient) {
        return new PatientResponse(
                patient.getId(),
                patient.getName(),
                patient.getBirth(),
                patient.getGender(),
                patient.getPhone()
        );
    }
}
