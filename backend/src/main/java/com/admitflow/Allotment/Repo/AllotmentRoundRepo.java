package com.admitflow.Allotment.Repo;

import com.admitflow.Allotment.Entity.AllotmentRound;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AllotmentRoundRepo
        extends JpaRepository<AllotmentRound, Long> {

    Optional<AllotmentRound> findByRoundIdAndInstitutionId(
            Long roundId,
            Long institutionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r FROM AllotmentRound r
            WHERE r.roundId = :roundId
              AND r.institutionId = :institutionId
            """)
    Optional<AllotmentRound> findByRoundIdAndInstitutionIdForUpdate(
            @Param("roundId") Long roundId,
            @Param("institutionId") Long institutionId);
}