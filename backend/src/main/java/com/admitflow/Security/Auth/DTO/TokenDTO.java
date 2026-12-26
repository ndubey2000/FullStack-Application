package com.admitflow.Security.Auth.DTO;

import com.admitflow.Security.Auth.Entity.Role;
import com.fasterxml.jackson.annotation.JsonIgnore;

public record TokenDTO(
        
        String accessToken,
        @JsonIgnore 
        String refreshToken,
        Role role,
        Long institutionId
) {}