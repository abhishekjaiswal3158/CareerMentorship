package com.ats.leads.dto;

import com.ats.leads.entity.LeadStatus;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** Fields left out stay as they are. An empty assignedTo removes the owner. */
public record LeadUpdateRequest(
    LeadStatus status,
    @Size(max = 200) String assignedTo,
    LocalDateTime followUpAt,
    boolean clearFollowUp,
    LocalDateTime counsellingAt,
    @Size(max = 4000, message = "The note is too long") String note) {
}
