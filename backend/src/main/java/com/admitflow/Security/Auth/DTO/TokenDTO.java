package com.admitflow.Security.Auth.DTO;

import com.admitflow.Institute.DTO.InstitutionOption;
import com.admitflow.Security.Auth.Entity.Role;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.List;

public record TokenDTO(
        String accessToken,
        String tokenType,
        @JsonIgnore String refreshToken,
        long expiresIn,
        Role role,
        Long institutionId,
        boolean institutionSelectionRequired,
        String challengeToken,
        List<InstitutionOption> institutions
) {
    public static TokenDTO bearer(
            String accessToken,
            String refreshToken,
            long expiresIn,
            Role role,
            Long institutionId) {
        return new TokenDTO(
                accessToken,
                "Bearer",
                refreshToken,
                expiresIn,
                role,
                institutionId,
                false,
                null,
                List.of());
    }

    public static TokenDTO selectionRequired(
            String challengeToken,
            List<InstitutionOption> institutions) {
        return new TokenDTO(
                null,
                null,
                null,
                0L,
                null,
                null,
                true,
                challengeToken,
                institutions);
    }
}