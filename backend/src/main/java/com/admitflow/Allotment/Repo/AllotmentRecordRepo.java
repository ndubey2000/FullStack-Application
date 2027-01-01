package com.admitflow.Allotment.Repo;

import com.admitflow.Allotment.Entity.AllotmentRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AllotmentRecordRepo
        extends JpaRepository<AllotmentRecord, Long> {
}