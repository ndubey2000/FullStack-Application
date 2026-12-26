package com.admitflow.Institute.DTO;

import jakarta.validation.constraints.Size;

public record UpdateInstitutionRequest(
            @Size(max = 64) String code,
            @Size(max = 255) String name,
            @Size(max = 32) String status
    ) {}
