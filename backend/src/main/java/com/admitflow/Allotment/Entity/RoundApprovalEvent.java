package com.admitflow.Allotment.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "audit_events")
public class RoundApprovalEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "event_id")
    private Long eventId;

    @Column(name = "institution_id", nullable = false)
    private Long institutionId;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "action", nullable = false, length = 128)
    private String action;

    @Column(name = "entity_type", nullable = false, length = 64)
    private String entityType;

    @Column(name = "entity_id")
    private Long entityId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected RoundApprovalEvent() {}

    public RoundApprovalEvent(
            Long institutionId,
            Long actorId,
            Long roundId,
            OffsetDateTime approvedAt) {

        this.institutionId = institutionId;
        this.actorId = actorId;
        this.action = "ROUND_APPROVED";
        this.entityType = "ALLOTMENT_ROUND";
        this.entityId = roundId;
        this.createdAt = approvedAt;
    }

    public Long getInstitutionId() {
        return institutionId;
    }

    public Long getActorId() {
        return actorId;
    }

    public String getAction() {
        return action;
    }

    public Long getEntityId() {
        return entityId;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}