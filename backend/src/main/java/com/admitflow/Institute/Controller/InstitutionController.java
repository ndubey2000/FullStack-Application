package com.admitflow.Institute.Controller;


import com.admitflow.Common.ApiResponse;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Institute.DTO.CreateInstitutionRequest;
import com.admitflow.Institute.DTO.InstitutionResponse;
import com.admitflow.Institute.DTO.UpdateInstitutionRequest;
import com.admitflow.Institute.Entity.Institution;
import com.admitflow.Institute.Service.InstitutionService;
import com.admitflow.Security.Auth.Model.UserData;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/institution")
public class InstitutionController {

    private final InstitutionService institutionService;

    public InstitutionController(InstitutionService institutionService) {
        this.institutionService = institutionService;
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InstitutionResponse>> create(
            @Valid @RequestBody CreateInstitutionRequest request) {
        Institution created = institutionService.create(request.code(), request.name());
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Institution created", InstitutionResponse.from(created)));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','APPLICANT','ADMIN_STAFF')")
    public ResponseEntity<ApiResponse<List<InstitutionResponse>>> findAll() {
        List<InstitutionResponse> items = institutionService.findAll()
                .stream()
                .map(InstitutionResponse::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(items));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','APPLICANT','ADMIN_STAFF')")
    public ResponseEntity<ApiResponse<InstitutionResponse>> findById(@AuthenticationPrincipal UserData actor,@PathVariable Long id) throws GeneralException {
        Institution institution = institutionService.findById(id,actor);
        return ResponseEntity.ok(ApiResponse.ok(InstitutionResponse.from(institution)));
    }

    @GetMapping("/by-code/{code}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','APPLICANT','ADMIN_STAFF')")
    public ResponseEntity<ApiResponse<InstitutionResponse>> findByCode(@AuthenticationPrincipal UserData actor,@PathVariable String code) throws GeneralException {
        Institution institution = institutionService.findByCode(code,actor);
        return ResponseEntity.ok(ApiResponse.ok(InstitutionResponse.from(institution)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN_STAFF')")
    public ResponseEntity<ApiResponse<InstitutionResponse>> update(
            @AuthenticationPrincipal UserData actor,
            @PathVariable Long id,
            @Valid @RequestBody UpdateInstitutionRequest request) throws GeneralException {
        Institution updated = institutionService.update(
                id,
                request.code(),
                request.name(),
                request.status(),
                actor
        );
        return ResponseEntity.ok(ApiResponse.ok("Institution updated", InstitutionResponse.from(updated)));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN_STAFF')")
    public ResponseEntity<ApiResponse<Void>> updateStatus(
            @AuthenticationPrincipal UserData actor,
            @PathVariable Long id,
            @RequestParam @NotBlank String status) throws GeneralException {
        boolean updated = institutionService.changeActiveStatus(id, status,actor);
        if (!updated) {
            return ResponseEntity
                    .status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Institution not found: " + id));
        }
        return ResponseEntity.ok(ApiResponse.ok("Institution status updated", null));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN_STAFF')")
    public ResponseEntity<ApiResponse<Void>> delete(@AuthenticationPrincipal UserData actor, @PathVariable Long id) throws GeneralException {
        boolean deactivated = institutionService.delete(id,actor);
        if (!deactivated) {
            return ResponseEntity
                    .status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Institution not found: " + id));
        }
        return ResponseEntity.ok(ApiResponse.ok("Institution deactivated", null));
    }
}