package com.admitflow.Institute.DTO;

import com.admitflow.Institute.Entity.Institution;

public record InstitutionOption(
        Long institutionId,
        String code,
        String name
) {
        public static InstitutionOption from(Institution entity) {
                return new InstitutionOption(
                        entity.getInstitutionId(),
                        entity.getCode(),
                        entity.getName()
                );
        }
}