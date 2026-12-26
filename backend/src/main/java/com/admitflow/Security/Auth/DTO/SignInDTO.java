package com.admitflow.Security.Auth.DTO;

import org.hibernate.validator.constraints.Length;

import jakarta.validation.constraints.Email;

public record SignInDTO(
    @Email 
    String email,
    @Length(min = 8,  max = 15, message = "Password must be at least 8 and at max 15 characters long")
    String password
) {
    
}
