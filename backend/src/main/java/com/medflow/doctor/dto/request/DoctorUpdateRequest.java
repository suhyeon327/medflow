package com.medflow.doctor.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class DoctorUpdateRequest {

    @NotNull
    private Long hospitalId;

    @NotBlank
    @Size(max = 50)
    private String name;

    @NotBlank
    @Size(max = 30)
    private String licenseNumber;

    @Size(max = 100)
    private String specialty;

    @Size(max = 1000)
    private String introduction;
}
