package com.admitflow.Allotment.Repo;

import com.admitflow.Allotment.Entity.BranchPreference;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BranchPreferenceRepo
        extends JpaRepository<BranchPreference, Long> {

    @Query(
            value = "SELECT bp.* "
                    + "FROM branch_preferences bp "
                    + "JOIN applications a "
                    + "ON a.application_id = bp.application_id "
                    + "WHERE a.institution_id = :institutionId "
                    + "ORDER BY bp.application_id, bp.pref_order",
            nativeQuery = true)
    List<BranchPreference> findForInstitution(
            @Param("institutionId") Long institutionId);
}