package com.admitflow.Allotment.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "branch_preferences")
public class BranchPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "pref_id")
    private Long prefId;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "pref_order", nullable = false)
    private int prefOrder;

    protected BranchPreference() {}

    public BranchPreference(
            Long applicationId,
            Long branchId,
            int prefOrder) {

        this.applicationId = applicationId;
        this.branchId = branchId;
        this.prefOrder = prefOrder;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public Long getBranchId() {
        return branchId;
    }

    public int getPrefOrder() {
        return prefOrder;
    }
}