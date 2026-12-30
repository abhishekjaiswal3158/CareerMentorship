package com.ats.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Records who changed what. Runs inside the caller's transaction, so a change and its record are saved together. */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditEventRepository repository;

    public void record(String actor, String action, String entityType, Object entityId, String detail) {
        repository.save(AuditEvent.builder()
            .actor(actor)
            .action(action)
            .entityType(entityType)
            .entityId(entityId == null ? null : entityId.toString())
            .detail(detail)
            .build());
    }
}
