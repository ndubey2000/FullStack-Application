package com.admitflow.Application.DTO;

import com.admitflow.Application.Entity.Applicant;
import com.admitflow.Application.Entity.Application;

public record ApplicationResponse(
        Long applicationId,
        String applicationNo,
        String applicantName,
        String category,
        String status
) {
    public static ApplicationResponse from(Application application, Applicant applicant) {
        return new ApplicationResponse(
                application.getApplicationId(),
                application.getApplicationNo(),
                applicant.getName(),
                application.getCategory(),
                application.getStatus());
    }
}