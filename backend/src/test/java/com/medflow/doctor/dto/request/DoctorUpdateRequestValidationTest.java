package com.medflow.doctor.dto.request;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class DoctorUpdateRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void 문자열이_컬럼_최대_길이면_Validation을_통과한다() {
        DoctorUpdateRequest request = request(50, 30, 100);

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void 문자열이_컬럼_최대_길이를_초과하면_Validation에_실패한다() {
        DoctorUpdateRequest request = request(51, 31, 101);

        assertThat(validator.validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("name", "licenseNumber", "specialty");
    }

    @Test
    void 전문과목이_비어있으면_Validation에_실패한다() {
        DoctorUpdateRequest request = request(50, 30, 0);

        assertThat(validator.validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("specialty");
    }

    private DoctorUpdateRequest request(
            int nameLength,
            int licenseNumberLength,
            int specialtyLength
    ) {
        DoctorUpdateRequest request = new DoctorUpdateRequest();
        ReflectionTestUtils.setField(request, "hospitalId", 1L);
        ReflectionTestUtils.setField(request, "name", "가".repeat(nameLength));
        ReflectionTestUtils.setField(request, "licenseNumber", "L".repeat(licenseNumberLength));
        ReflectionTestUtils.setField(request, "specialty", "가".repeat(specialtyLength));
        return request;
    }
}
