package com.campuspulse.dto;

public record MessageResponse(
        String message,
        EmailDeliveryOutcome emailDelivery
) {
    public MessageResponse(String message) {
        this(message, null);
    }
}
