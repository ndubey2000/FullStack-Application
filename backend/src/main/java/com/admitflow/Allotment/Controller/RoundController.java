package com.admitflow.Allotment.Controller;

import com.admitflow.Allotment.DTO.RoundApprovalResponse;
import com.admitflow.Allotment.DTO.RoundResultResponse;
import com.admitflow.Allotment.Service.RoundApprovalService;
import com.admitflow.Allotment.Service.RoundResultService;
import com.admitflow.Common.ApiResponse;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Model.UserData;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rounds")
public class RoundController {

    private final RoundApprovalService roundApprovalService;
    private final RoundResultService roundResultService;

    public RoundController(
            RoundApprovalService roundApprovalService,
            RoundResultService roundResultService) {

        this.roundApprovalService = roundApprovalService;
        this.roundResultService = roundResultService;
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('PRINCIPAL')")
    public ResponseEntity<ApiResponse<RoundApprovalResponse>> approve(
            @PathVariable("id") Long roundId,
            @AuthenticationPrincipal UserData actor)
            throws GeneralException {

        return ResponseEntity.ok(ApiResponse.ok(
                "Round approved successfully",
                roundApprovalService.approve(roundId, actor)));
    }

    @GetMapping("/{id}/allotments")
    @PreAuthorize("""
            hasAnyRole('APPLICANT', 'PRINCIPAL', 'ADMIN_STAFF',
                       'OFFICE_STAFF', 'ADMISSIONS_IN_CHARGE')
            """)
    public ResponseEntity<ApiResponse<List<RoundResultResponse>>> getResults(
            @PathVariable("id") Long roundId,
            @AuthenticationPrincipal UserData actor)
            throws GeneralException {

        return ResponseEntity.ok(ApiResponse.ok(
                roundResultService.getResults(roundId, actor)));
    }
}