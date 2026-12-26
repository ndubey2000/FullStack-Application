package com.admitflow.Application.Controller;

import com.admitflow.Application.DTO.ApplicationResponse;
import com.admitflow.Application.DTO.SubmitApplicationRequest;
import com.admitflow.Application.Service.ApplicationService;
import com.admitflow.Common.ApiResponse;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Model.UserData;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/applications")
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping
    @PreAuthorize("hasRole('APPLICANT')")
    public ResponseEntity<ApiResponse<ApplicationResponse>> submit(
            @AuthenticationPrincipal UserData actor,
            @Valid @RequestBody SubmitApplicationRequest request) throws GeneralException {
        ApplicationResponse saved = applicationService.submit(request, actor);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Application submitted", saved));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OFFICE_STAFF','ADMIN_STAFF')")
    public ResponseEntity<ApiResponse<List<ApplicationResponse>>> list(@AuthenticationPrincipal UserData actor) {
        return ResponseEntity.ok(ApiResponse.ok(applicationService.listForStaff(actor)));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('APPLICANT')")
    public ResponseEntity<ApiResponse<ApplicationResponse>> findMine(@AuthenticationPrincipal UserData actor) {
        return ResponseEntity.ok(ApiResponse.ok(applicationService.findMine(actor)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('APPLICANT','OFFICE_STAFF','ADMIN_STAFF','ADMISSIONS_IN_CHARGE','PRINCIPAL')")
    public ResponseEntity<ApiResponse<ApplicationResponse>> findById(
            @AuthenticationPrincipal UserData actor,
            @PathVariable Long id) throws GeneralException {
        return ResponseEntity.ok(ApiResponse.ok(applicationService.findById(id, actor)));
    }
}