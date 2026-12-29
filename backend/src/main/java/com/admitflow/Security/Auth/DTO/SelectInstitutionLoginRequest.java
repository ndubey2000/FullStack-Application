package com.admitflow.Security.Auth.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SelectInstitutionLoginRequest(
        @NotBlank String challengeToken,
        @NotNull Long institutionId
) {}