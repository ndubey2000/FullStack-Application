package com.admitflow.Security.Auth.DTO;


import jakarta.validation.constraints.NotBlank;

import org.hibernate.validator.constraints.Length;

public record ChangePasswordRequest(
        String currentPassword, // required for self-service; optional for admin reset
        @NotBlank
        @Length(min = 8, max = 15, message = "Password must be between 8 and 15 characters long")
        String newPassword
) {}