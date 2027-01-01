package com.admitflow.Allotment.Repo;

import com.admitflow.Allotment.Entity.SeatMatrix;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeatMatrixRepo
        extends JpaRepository<SeatMatrix, Long> {

    @Query(
            value = "SELECT sm.* "
                    + "FROM seat_matrix sm "
                    + "JOIN branches b ON b.branch_id = sm.branch_id "
                    + "JOIN allotment_rounds r ON r.round_id = sm.round_id "
                    + "WHERE sm.round_id = :roundId "
                    + "AND b.institution_id = :institutionId "
                    + "AND r.institution_id = :institutionId",
            nativeQuery = true)
    List<SeatMatrix> findForRound(
            @Param("roundId") Long roundId,
            @Param("institutionId") Long institutionId);

    @Query(
            value = "SELECT branch_id FROM branches "
                    + "WHERE institution_id = :institutionId",
            nativeQuery = true)
    List<Long> findInstitutionBranchIds(
            @Param("institutionId") Long institutionId);
}