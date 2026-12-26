package com.admitflow.Application.DTO;

import com.admitflow.Application.Entity.DocumentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewDocumentRequest(
        @NotNull(message = "Choose verified or rejected")
        DocumentStatus status,

        @Size(max = 500, message = "Keep the reason under 500 characters")
        String reason
) {}