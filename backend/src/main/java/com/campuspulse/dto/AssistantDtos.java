package com.campuspulse.dto;

import com.campuspulse.entity.TicketPriority;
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

    public record CategorizeTicketRequest(
            @NotBlank(message = "Issue title is required")
            @Size(min = 3, max = 200, message = "Title must be between 3 and 200 characters")
            String title,

            @NotBlank(message = "Issue description is required")
            @Size(min = 5, max = 4000, message = "Description must be between 5 and 4000 characters")
            String description,

            @Size(max = 200, message = "Location must not exceed 200 characters")
            String location
    ) {
    }

    public record CategorizeTicketResponse(
            UUID categoryId,
            String categoryName,
            UUID departmentId,
            String departmentName,
            TicketPriority suggestedPriority,
            String rationale,
            String model,
            Instant generatedAt
    ) {
    }
}
