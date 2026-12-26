package com.admitflow.Security.Auth.DTO;

import com.admitflow.Security.Auth.Entity.Role;

import jakarta.validation.constraints.NotNull;

public record ChangeRoleRequest(
        @NotNull(message = "Role is required")
        Role role
) {}