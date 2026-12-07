package com.campuspulse.entity;

public enum TicketUrgency {
    ROUTINE("Routine (whenever possible)"),
    SOON("Soon (within a few days)"),
    URGENT("Urgent (needs quick attention)");

    private final String label;

    TicketUrgency(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
