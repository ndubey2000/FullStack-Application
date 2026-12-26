package com.admitflow.Application.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "applications")
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "application_id")
    private Long applicationId;

    @Column(name = "institution_id", nullable = false, updatable = false)
    private Long institutionId;

    @Column(name = "applicant_id", nullable = false, updatable = false)
    private Long applicantId;

    @Column(name = "application_no", nullable = false, length = 64)
    private String applicationNo;

    @Column(name = "category", length = 64)
    private String category;

    @Column(name = "status", nullable = false, length = 64)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Application() {}

    public Application(Long institutionId, Long applicantId, String applicationNo, String category) {
        this.institutionId = institutionId;
        this.applicantId = applicantId;
        this.applicationNo = applicationNo;
        this.category = category;
        this.status = "SUBMITTED";
        this.createdAt = OffsetDateTime.now();
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public Long getApplicantId() {
        return applicantId;
    }

    public String getApplicationNo() {
        return applicationNo;
    }

    public String getCategory() {
        return category;
    }

    public String getStatus() {
        return status;
    }
}