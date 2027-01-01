package com.admitflow.Allotment.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "allotment_rounds")
public class AllotmentRound {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "round_id")
    private Long roundId;

    @Column(name = "institution_id", nullable = false, updatable = false)
    private Long institutionId;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "approved_by")
    private Long approvedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected AllotmentRound() {}

    public AllotmentRound(Long institutionId) {
        this.institutionId = institutionId;
        this.status = "DRAFT";
        this.createdAt = OffsetDateTime.now();
    }

    public Long getRoundId() {
        return roundId;
    }

    public Long getInstitutionId() {
        return institutionId;
    }

    public String getStatus() {
        return status;
    }

    public Long getApprovedBy() {
        return approvedBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void markProvisional() {
        this.status = "PROVISIONAL";
    }

    public void markApproved(Long userId) {
        this.status = "APPROVED";
        this.approvedBy = userId;
    }
}