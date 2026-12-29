package com.admitflow.Security.Auth.DTO;

import com.admitflow.Security.Auth.Entity.Role;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;

public record ChangeRoleRequest(
        @Email(message = "Invalid email format")
        String email,
        @NotNull(message = "Role is required")
        Role role
) {}