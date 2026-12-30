package com.ats.leads.entity;

public enum LeadStatus {
    NEW, CONTACTED, COUNSELLING_SCHEDULED, PROGRAM_RECOMMENDED, PAYMENT_PENDING, ENROLLED,
    FOLLOW_UP_LATER, NOT_INTERESTED, CLOSED;

    public boolean isOpen() {
        return this != ENROLLED && this != NOT_INTERESTED && this != CLOSED;
    }
}
