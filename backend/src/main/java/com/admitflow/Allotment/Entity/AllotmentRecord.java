package com.admitflow.Allotment.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "allotments")
public class AllotmentRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "allotment_id")
    private Long allotmentId;

    @Column(name = "round_id", nullable = false)
    private Long roundId;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "category", nullable = false, length = 64)
    private String category;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "reason")
    private String reason;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected AllotmentRecord() {}

    public AllotmentRecord(
            Long roundId,
            Long applicationId,
            Long branchId,
            String category,
            String reason) {

        this.roundId = roundId;
        this.applicationId = applicationId;
        this.branchId = branchId;
        this.category = category;
        this.status = "ALLOTTED";
        this.reason = reason;
        this.createdAt = OffsetDateTime.now();
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public Long getBranchId() {
        return branchId;
    }

    public String getCategory() {
        return category;
    }
}