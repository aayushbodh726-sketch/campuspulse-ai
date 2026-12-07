package com.campuspulse.entity;

public enum TicketImpact {
    INDIVIDUAL("Only me"),
    SMALL_GROUP("A few students / small group"),
    MANY("Many students / whole class"),
    CAMPUS("Entire building or campus");

    private final String label;

    TicketImpact(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
