package com.admitflow.Application.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(name = "applicants")
@Getter 
@Setter 
public class Applicant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "applicant_id")
    private Long applicantId;

    @Column(name = "institution_id", nullable = false, updatable = false)
    private Long institutionId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "dob")
    private LocalDate dob;

    @Column(name = "mobile", length = 32)
    private String mobile;

    @Column(name = "email")
    private String email;

    @Column(name = "cet_roll_no", length = 64)
    private String cetRollNo;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Applicant() {}

    public Applicant(Long institutionId, String name, LocalDate dob,
            String mobile, String email, String cetRollNo) {
        this.institutionId = institutionId;
        this.name = name;
        this.dob = dob;
        this.mobile = mobile;
        this.email = email;
        this.cetRollNo = cetRollNo;
        this.createdAt = OffsetDateTime.now();
    }

    public Long getApplicantId() {
        return applicantId;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }
}