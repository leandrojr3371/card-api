package com.hyperativa.card.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

public class CardDTO {

    @Getter
    @Builder
    public static class SingleCardRequest {

        @NotBlank(message = "Card number is required")
        @Pattern(
                regexp = "^[0-9]{13,19}$",
                message = "Card number must contain only digits, between 13 and 19 characters"
        )
        private final String cardNumber;
    }

    @Getter
    @Builder
    public static class CardResponse {
        private final Long id;
        private final String cardIdentifier;
        private final String status;
        private final LocalDateTime createdAt;
        private final Long batchId;
        private final String message;
    }

    @Getter
    @Builder
    public static class LookupResponse {
        private final boolean exists;
        private final Long id;
        private final String status;
        private final String message;
    }

    @Getter
    @Builder
    public static class CardPageResponse {
        private final List<CardResponse> content;
        private final int page;
        private final int size;
        private final long totalElements;
        private final int totalPages;
        private final boolean last;
    }

    @Getter
    @Builder
    public static class BatchResponse {
        private final Long id;
        private final String batchName;
        private final String status;
        private final Integer totalCards;
        private final LocalDateTime createdAt;
        private final String message;
    }

    @Getter
    @Builder
    public static class BatchPageResponse {
        private final List<BatchResponse> content;
        private final int page;
        private final int size;
        private final long totalElements;
        private final int totalPages;
        private final boolean last;
    }

    @Getter
    @Builder
    public static class LookupRequest {
        @NotBlank(message = "Card number is required")
        private final String cardNumber;
    }
}
