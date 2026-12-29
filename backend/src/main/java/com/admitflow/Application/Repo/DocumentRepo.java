package com.admitflow.Application.Repo;

import com.admitflow.Application.Entity.ApplicantDocument;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentRepo extends JpaRepository<ApplicantDocument, Long> {

    List<ApplicantDocument> findByApplicationIdOrderByDocIdAsc(Long applicationId);

    Optional<ApplicantDocument> findByDocIdAndApplicationId(Long docId, Long applicationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM ApplicantDocument d WHERE d.docId = :docId AND d.applicationId = :applicationId")
    Optional<ApplicantDocument> findByDocIdAndApplicationIdForUpdate(
            @Param("docId") Long docId,
            @Param("applicationId") Long applicationId);
    
}