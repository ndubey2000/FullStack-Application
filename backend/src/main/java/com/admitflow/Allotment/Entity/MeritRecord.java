package com.admitflow.Allotment.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "merit_records")
public class MeritRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "merit_id")
    private Long meritId;

    @Column(name = "round_id", nullable = false)
    private Long roundId;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "rank", nullable = false)
    private int rank;

    @Column(name = "cet_percentile", precision = 7, scale = 4)
    private BigDecimal cetPercentile;

    protected MeritRecord() {}

    public MeritRecord(
            Long roundId,
            Long applicationId,
            int rank,
            BigDecimal cetPercentile) {

        this.roundId = roundId;
        this.applicationId = applicationId;
        this.rank = rank;
        this.cetPercentile = cetPercentile;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public int getRank() {
        return rank;
    }
}