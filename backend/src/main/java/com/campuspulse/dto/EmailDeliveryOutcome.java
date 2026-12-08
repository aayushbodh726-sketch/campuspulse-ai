package com.campuspulse.dto;

public record EmailDeliveryOutcome(
        boolean sent,
        String status,
        String message
) {
    public static EmailDeliveryOutcome delivered(String message) {
        return new EmailDeliveryOutcome(true, "SENT", message);
    }

    public static EmailDeliveryOutcome notConfigured(String message) {
        return new EmailDeliveryOutcome(false, "NOT_CONFIGURED", message);
    }

    public static EmailDeliveryOutcome failed(String message) {
        return new EmailDeliveryOutcome(false, "FAILED", message);
    }
}
