package com.admitflow.Institute.DTO;

import com.admitflow.Institute.Entity.Institution;

public record InstitutionResponse(
            Long institutionId,
            String code,
            String name,
            String status
    ) {
        public static InstitutionResponse from(Institution entity) {
            return new InstitutionResponse(
                    entity.getInstitutionId(),
                    entity.getCode(),
                    entity.getName(),
                    entity.getStatus() != null ? entity.getStatus().name() : null
            );
        }
    }