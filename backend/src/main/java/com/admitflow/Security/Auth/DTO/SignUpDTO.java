package com.admitflow.Security.Auth.DTO;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.hibernate.validator.constraints.Length;

public record SignUpDTO(
        @NotNull(message = "Institution id is required")
        @Positive(message = "Institution id must be positive")
        Long institutionId,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        String email,

        @NotBlank(message = "Password is required")
        @Length(min = 8, max = 15, message = "Password must be between 8 and 15 characters long")
        String password
) {}