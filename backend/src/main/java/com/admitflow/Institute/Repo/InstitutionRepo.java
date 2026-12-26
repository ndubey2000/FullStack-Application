package com.admitflow.Institute.Repo;

import com.admitflow.Institute.Entity.Institution;
import com.admitflow.Institute.Entity.InstitutionStatus;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InstitutionRepo extends JpaRepository<Institution, Long> {

    boolean existsByCode(String code);

    Optional<Institution> findByCode(String code);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE Institution i
        SET i.status = :status
        WHERE i.institutionId = :id
        """)
    int updateStatusById(@Param("id") Long id, @Param("status") InstitutionStatus status);
}