package com.admitflow.Allotment.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "seat_matrix")
public class SeatMatrix {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "matrix_id")
    private Long matrixId;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "round_id", nullable = false)
    private Long roundId;

    @Column(name = "category", nullable = false, length = 64)
    private String category;

    @Column(name = "total_seats", nullable = false)
    private int totalSeats;

    @Column(name = "vacant_seats", nullable = false)
    private int vacantSeats;

    protected SeatMatrix() {}

    public Long getBranchId() {
        return branchId;
    }

    public Long getRoundId() {
        return roundId;
    }

    public String getCategory() {
        return category;
    }

    public int getTotalSeats() {
        return totalSeats;
    }

    public int getVacantSeats() {
        return vacantSeats;
    }

    public void updateVacantSeats(int vacantSeats) {

        if (vacantSeats < 0 || vacantSeats > totalSeats) {
            throw new IllegalArgumentException(
                    "Invalid vacant seat count");
        }

        this.vacantSeats = vacantSeats;
    }
}