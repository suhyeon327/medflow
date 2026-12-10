package com.medflow.patient.dto.request;

import com.medflow.patient.entity.Gender;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class PatientUpdateRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void 정상_환자_수정_요청은_Validation을_통과한다() {
        // given
        PatientUpdateRequest request = new PatientUpdateRequest(
                "홍길동", LocalDate.of(1999, 5, 20), Gender.MALE, "01012345678"
        );

        // when
        var violations = validator.validate(request);

        // then
        assertThat(violations).isEmpty();
    }

    @Test
    void 필수값이_없으면_Validation에_실패한다() {
        // given
        PatientUpdateRequest request = new PatientUpdateRequest(" ", null, null, " ");

        // when
        var violations = validator.validate(request);

        // then
        assertThat(violations).extracting(violation -> violation.getPropertyPath().toString())
                .contains("name", "birth", "gender", "phone");
    }

    @Test
    void 전화번호가_10자리_미만이면_Validation에_실패한다() {
        // given
        PatientUpdateRequest request = new PatientUpdateRequest(
                "홍길동", LocalDate.of(1999, 5, 20), Gender.MALE, "010123456"
        );

        // when
        var violations = validator.validate(request);

        // then
        assertThat(violations).anySatisfy(violation -> {
            assertThat(violation.getPropertyPath().toString()).isEqualTo("phone");
            assertThat(violation.getMessage()).isEqualTo("전화번호 형식이 올바르지 않습니다.");
        });
    }

    @Test
    void 전화번호에_하이픈이_포함되어도_회원가입과_같이_Validation을_통과한다() {
        // given
        PatientUpdateRequest request = new PatientUpdateRequest(
                "홍길동", LocalDate.of(1999, 5, 20), Gender.MALE, "010-1234-5678"
        );

        // when
        var violations = validator.validate(request);

        // then
        assertThat(violations).isEmpty();
    }

    @Test
    void 하이픈_위치가_올바르지_않으면_Validation에_실패한다() {
        // given
        PatientUpdateRequest request = new PatientUpdateRequest(
                "홍길동", LocalDate.of(1999, 5, 20), Gender.MALE, "01-01234-5678"
        );

        // when
        var violations = validator.validate(request);

        // then
        assertThat(violations).extracting(violation -> violation.getPropertyPath().toString())
                .contains("phone");
    }

    @Test
    void 이름과_전화번호가_최대_길이면_Validation을_통과한다() {
        PatientUpdateRequest request = new PatientUpdateRequest(
                "가".repeat(50), LocalDate.of(1999, 5, 20), Gender.MALE, "01012345678"
        );

        var violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    @Test
    void 이름과_전화번호가_최대_길이를_초과하면_Validation에_실패한다() {
        PatientUpdateRequest request = new PatientUpdateRequest(
                "가".repeat(51), LocalDate.of(1999, 5, 20), Gender.MALE, "010123456789"
        );

        var violations = validator.validate(request);

        assertThat(violations).extracting(violation -> violation.getPropertyPath().toString())
                .contains("name", "phone");
    }
}
