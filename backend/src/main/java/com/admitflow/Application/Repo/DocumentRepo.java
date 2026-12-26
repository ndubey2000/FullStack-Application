package com.admitflow.Application.Repo;

import com.admitflow.Application.Entity.ApplicantDocument;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRepo extends JpaRepository<ApplicantDocument, Long> {

    List<ApplicantDocument> findByApplicationIdOrderByDocIdAsc(Long applicationId);

    Optional<ApplicantDocument> findByDocIdAndApplicationId(Long docId, Long applicationId);
}