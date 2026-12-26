package com.admitflow.Institute.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateInstitutionRequest(
            @NotBlank @Size(max = 64) String code,
            @NotBlank @Size(max = 255) String name
    ) {}