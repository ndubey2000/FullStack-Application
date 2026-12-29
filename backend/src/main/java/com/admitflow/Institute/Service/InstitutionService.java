package com.admitflow.Institute.Service;

import com.admitflow.Exception.GeneralException;
import com.admitflow.Institute.Entity.Institution;
import com.admitflow.Institute.Entity.InstitutionStatus;
import com.admitflow.Institute.Repo.InstitutionRepo;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Model.UserData;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class InstitutionService {

    private static final Logger log = LoggerFactory.getLogger(InstitutionService.class);

    private final InstitutionRepo institutionRepo;

    public InstitutionService(InstitutionRepo institutionRepo) {
        this.institutionRepo = institutionRepo;
    }

    @Transactional(readOnly = false)
    public Institution create(String code, String name) {
        String normalizedCode = normalizeCode(code);
        String normalizedName = normalizeName(name);

        if (institutionRepo.existsByCode(normalizedCode)) {
            log.warn("Rejected institution create; duplicate code={}", normalizedCode);
            throw new IllegalArgumentException("Institution code already exists: " + normalizedCode);
        }

        Institution institution = new Institution(normalizedCode, normalizedName);
        Institution saved = institutionRepo.save(institution);
        log.info("Created institution id={} code={} status={}",
                saved.getInstitutionId(), saved.getCode(), saved.getStatus());
        return saved;
    }

    public List<Institution> findAll() {
        return institutionRepo.findAll();
    }

    public Institution findById(Long id, UserData actor) throws GeneralException {
        if(actor.getRole()!=Role.APPLICANT || actor.getRole()!=Role.SUPER_ADMIN) assertTenantAccess(actor, id);
        return institutionRepo.findById(id)
                .orElseThrow(() -> {
                    log.warn("Institution not found id={}", id);
                    return new NoSuchElementException("Institution not found: " + id);
                });
    }

    public Institution findByCode(String code, UserData actor) throws GeneralException {
        String normalizedCode = normalizeCode(code);
        Institution institution = institutionRepo.findByCode(normalizedCode)
                .orElseThrow(() -> {
                    log.warn("Institution not found code={}", normalizedCode);
                    return new NoSuchElementException("Institution not found with code: " + normalizedCode);
                });
        if(actor.getRole()!=Role.APPLICANT) assertTenantAccess(actor, institution.getInstitutionId());
        return institution;
    }

    @Transactional(readOnly = false)
    public Institution update(Long id, String code, String name, String status, UserData actor)
            throws GeneralException {
        assertTenantAccess(actor, id);
        Institution existing = institutionRepo.findById(id).orElseThrow(()->
            new NoSuchElementException("Institution not found: " + id)
        );
        if (code != null && !code.isBlank()) {
            String normalizedCode = normalizeCode(code);
            if (!normalizedCode.equals(existing.getCode()) && institutionRepo.existsByCode(normalizedCode)) {
                log.warn("Rejected institution update id={}; duplicate code={}", id, normalizedCode);
                throw new IllegalArgumentException("Institution code already exists: " + normalizedCode);
            }
            existing.setCode(normalizedCode);
        }

        if (name != null && !name.isBlank()) {
            existing.setName(name.trim());
        }

        if (status != null) {
            existing.setStatus(normalizeStatus(status));
        }

        Institution saved = institutionRepo.save(existing);
        log.info("Updated institution id={} code={} status={}",
                saved.getInstitutionId(), saved.getCode(), saved.getStatus());
        return saved;
    }

    @Transactional(readOnly = false)
    public boolean changeActiveStatus(Long instituteId, String status, UserData actor) throws GeneralException {
        assertTenantAccess(actor,instituteId);
        InstitutionStatus newStatus = normalizeStatus(status);
        int ok = institutionRepo.updateStatusById(instituteId, newStatus);
        if (ok == 1) {
            log.info("Updated institution status id={} status={}", instituteId, newStatus);
            return true;
        }
        log.warn("Status update affected 0 rows; id={} targetStatus={}", instituteId, newStatus);
        return false;
    }

    @Transactional(readOnly = false)
    public boolean delete(Long id, UserData actor) throws GeneralException {
        assertTenantAccess(actor, id);
        int ok = institutionRepo.updateStatusById(id, InstitutionStatus.INACTIVE);
        if (ok == 1) {
            log.info("Deactivated institution id={}", id);
            return true;
        }
        log.warn("Deactivate affected 0 rows; id={}", id);
        return false;
    }

    private String normalizeCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Institution code is required");
        }
        return code.trim().toUpperCase();
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Institution name is required");
        }
        return name.trim();
    }

    private InstitutionStatus normalizeStatus(String status) throws GeneralException {
        status = status.trim();
        try {
            return InstitutionStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid institution status value received");
            throw new GeneralException("400:INVALID STATUS");
        }
    }

    private void assertTenantAccess(UserData actor, Long targetInstitutionId) throws GeneralException {
        if (actor == null) {
            throw new GeneralException("401:Unauthorized");
        }
        if (actor.getRole() == Role.ADMIN_STAFF) {
            if (actor.getInstitutionId() == null || !Objects.equals(actor.getInstitutionId(), targetInstitutionId)) {
                throw new GeneralException("404:Institute Not Found");
            }
        }
    }
}