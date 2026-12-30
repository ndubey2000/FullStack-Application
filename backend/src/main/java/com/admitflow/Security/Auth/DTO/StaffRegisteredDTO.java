package com.admitflow.Security.Auth.DTO;

import java.time.Instant;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Entity.Users;

public record StaffRegisteredDTO(
        Long userId,
        String email,
        Role role,
        Instant createdAt
) {
    public static StaffRegisteredDTO from(Users user) {
        return new StaffRegisteredDTO(
                user.getUserId(),
                user.getEmail(),
                user.getRole(),
                user.getCreatedAt()
        );
    }
}