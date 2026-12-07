package com.campuspulse.entity;

public enum TicketPriority {
    LOW("Low", 120),
    MEDIUM("Medium", 72),
    HIGH("High", 24),
    CRITICAL("Critical", 4);

    private final String label;
    private final int slaHours;

    TicketPriority(String label, int slaHours) {
        this.label = label;
        this.slaHours = slaHours;
    }

    public String getLabel() {
        return label;
    }

    public int getSlaHours() {
        return slaHours;
    }
}
