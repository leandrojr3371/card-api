package com.hyperativa.card.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cards")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Card {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "card_identifier", nullable = false, length = 20)
    private String cardIdentifier;  // Line identifier from TXT: C1, C2, C3... or SINGLE

    @Column(name = "card_number", nullable = false, length = 500)
    private String cardNumber;  // AES-256 encrypted card number

    @Column(name = "card_hash", nullable = false, unique = true, length = 64)
    private String cardHash;  // SHA-256 hash — used for fast lookup and duplicate check

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private CardStatus status = CardStatus.ACTIVE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "batch_id")
    private CardBatch batch;  // null if card was inserted individually

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (status == null) {
            status = CardStatus.ACTIVE;
        }
    }

    /**
     * Card lifecycle status.
     * Following PCI-DSS compliance — never delete, always track.
     */
    public enum CardStatus {
        ACTIVE,    // card is valid — transactions authorized
        BLOCKED,   // blocked due to fraud or theft — reversible
        CANCELLED  // permanently cancelled by the holder
    }
}
