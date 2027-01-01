package com.admitflow.Allotment.Repo;

import com.admitflow.Allotment.Entity.RoundApprovalEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoundApprovalEventRepo
        extends JpaRepository<RoundApprovalEvent, Long> {
}