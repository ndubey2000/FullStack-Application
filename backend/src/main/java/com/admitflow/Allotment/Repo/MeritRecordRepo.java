package com.admitflow.Allotment.Repo;

import com.admitflow.Allotment.DTO.RoundResultResponse;
import com.admitflow.Allotment.Entity.MeritRecord;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MeritRecordRepo
        extends JpaRepository<MeritRecord, Long> {

    String RESULT_QUERY =
            "SELECT new com.admitflow.Allotment.DTO.RoundResultResponse("
            + "m.applicationId, "
            + "app.applicationNo, "
            + "m.rank, "
            + "m.cetPercentile, "
            + "a.branchId, "
            + "a.category, "
            + "COALESCE(a.status, 'NOT_ALLOTTED'), "
            + "a.reason) "
            + "FROM MeritRecord m "
            + "JOIN Application app "
            + "ON app.applicationId = m.applicationId "
            + "JOIN AllotmentRound r "
            + "ON r.roundId = m.roundId "
            + "LEFT JOIN AllotmentRecord a "
            + "ON a.roundId = m.roundId "
            + "AND a.applicationId = m.applicationId "
            + "WHERE m.roundId = :roundId "
            + "AND r.institutionId = :institutionId "
            + "AND app.institutionId = :institutionId ";

    @Query(RESULT_QUERY + "ORDER BY m.rank, m.applicationId")
    List<RoundResultResponse> findResultsForInstitution(
            @Param("roundId") Long roundId,
            @Param("institutionId") Long institutionId);

    @Query(RESULT_QUERY
            + "AND app.applicantId = :applicantId "
            + "ORDER BY m.rank, m.applicationId")
    List<RoundResultResponse> findResultsForApplicant(
            @Param("roundId") Long roundId,
            @Param("institutionId") Long institutionId,
            @Param("applicantId") Long applicantId);
}