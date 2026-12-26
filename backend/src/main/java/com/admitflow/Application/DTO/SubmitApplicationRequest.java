package com.admitflow.Application.DTO;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record SubmitApplicationRequest(
        @NotBlank(message = "Enter your full name")
        @Size(max = 255)
        String name,

        @NotNull(message = "Enter your date of birth")
        @Past(message = "Date of birth must be in the past")
        LocalDate dob,

        @NotBlank(message = "Enter your mobile number")
        @Pattern(regexp = "[6-9][0-9]{9}", message = "Enter a 10-digit mobile number, without +91")
        String mobile,

        @NotBlank(message = "Enter your email")
        @Email(message = "Enter a valid email address")
        String email,

        @NotBlank(message = "Enter your CET roll number")
        @Size(max = 64)
        String cetRollNo,

        @NotBlank(message = "Choose your category")
        @Pattern(regexp = "OPEN|SC|ST|OBC|VJ_NT|SEBC|EWS", message = "Choose a category from the list")
        String category
) {}