package com.campuspulse.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AssistantDtos {

    private AssistantDtos() {
    }

    public record ConversationTurn(
            @NotBlank(message = "Turn role is required")
            String role,

            @NotBlank(message = "Turn message is required")
            @Size(max = 1000, message = "Conversation turn must not exceed 1000 characters")
            String text
    ) {
    }

    public record AskRequest(
            @NotBlank(message = "Question is required")
            @Size(min = 2, max = 1000, message = "Question must be between 2 and 1000 characters")
            String question,

            @Valid
            @Size(max = 8, message = "Conversation history is limited to 8 recent messages")
            List<ConversationTurn> history
    ) {
    }

    public record AskResponse(
            String answer,
            String model,
            List<String> groundedSources,
            Instant generatedAt
    ) {
    }

    public record FaqResponse(
            UUID id,
            String question,
            String answer,
            String category
    ) {
    }

    public record InsightsBriefingResponse(
            String summary,
            String model,
            Instant generatedAt
    ) {
    }
}
