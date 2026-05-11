package com.hyperativa.card.application.service;

import com.hyperativa.card.domain.entity.Card;
import com.hyperativa.card.domain.entity.User;
import com.hyperativa.card.domain.exception.BusinessException;
import com.hyperativa.card.domain.exception.ResourceNotFoundException;
import com.hyperativa.card.infrastructure.repository.CardRepository;
import com.hyperativa.card.infrastructure.security.EncryptionService;
import com.hyperativa.card.presentation.dto.CardDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CardService — handles individual card operations.
 *
 * Security: card numbers are NEVER returned or logged (PCI-DSS).
 * Lifecycle: cards are never deleted — status tracks ACTIVE/BLOCKED/CANCELLED.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CardService {

    private final CardRepository cardRepository;
    private final EncryptionService encryptionService;

    /**
     * Inserts a single card number.
     * Encrypts the card and generates a hash for fast lookup.
     */
    @Transactional
    public CardDTO.CardResponse insertCard(CardDTO.SingleCardRequest request) {
        log.info("Inserting single card");

        String cardNumber = request.getCardNumber().trim();
        String cardHash = encryptionService.hash(cardNumber);

        if (cardRepository.existsByCardHash(cardHash)) {
            throw new BusinessException("Card already exists in the database");
        }

        String encryptedCard = encryptionService.encrypt(cardNumber);
        User currentUser = getCurrentUser();

        Card card = Card.builder()
                .cardIdentifier("SINGLE")
                .cardNumber(encryptedCard)
                .cardHash(cardHash)
                .status(Card.CardStatus.ACTIVE)
                .batch(null)
                .createdBy(currentUser)
                .build();

        Card saved = cardRepository.save(card);

        log.info("Card inserted successfully — id: {}", saved.getId());

        return toResponse(saved, "Card inserted successfully");
    }

    /**
     * Looks up a card by number using SHA-256 hash.
     * Returns status — BLOCKED cards are identified with specific message.
     * Card number is NEVER returned (PCI-DSS).
     */
    @Transactional(readOnly = true)
    public CardDTO.LookupResponse lookupCard(String cardNumber) {
        log.info("Looking up card — hash check only, number not logged");

        String cardHash = encryptionService.hash(cardNumber.trim());

        return cardRepository.findByCardHash(cardHash)
                .map(card -> {
                    log.info("Card found — id: {}, status: {}", card.getId(), card.getStatus());

                    String message = switch (card.getStatus()) {
                        case ACTIVE -> "Card found and active";
                        case BLOCKED -> "Card found but is currently blocked";
                        case CANCELLED -> "Card found but has been cancelled";
                    };

                    return CardDTO.LookupResponse.builder()
                            .exists(true)
                            .id(card.getId())
                            .status(card.getStatus().name())
                            .message(message)
                            .build();
                })
                .orElseGet(() -> {
                    log.info("Card not found");
                    return CardDTO.LookupResponse.builder()
                            .exists(false)
                            .id(null)
                            .status(null)
                            .message("Card not found in the database")
                            .build();
                });
    }

    /**
     * Gets a single card by ID.
     * Returns metadata only — card number is NEVER returned (PCI-DSS).
     */
    @Transactional(readOnly = true)
    public CardDTO.CardResponse getCard(Long cardId) {
        log.info("Getting card — id: {}", cardId);

        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Card", "id", cardId));

        return toResponse(card, "Card retrieved successfully");
    }

    /**
     * Lists cards with pagination and optional status filter.
     * Never loads all records into memory — database handles pagination.
     * Example: GET /api/v1/cards?page=0&size=50&status=BLOCKED
     */
    @Transactional(readOnly = true)
    public CardDTO.CardPageResponse getCards(Card.CardStatus status, Pageable pageable) {
        log.info("Listing cards — status filter: {}, page: {}, size: {}",
                status, pageable.getPageNumber(), pageable.getPageSize());

        Page<Card> page = status != null
                ? cardRepository.findAllByStatus(status, pageable)
                : cardRepository.findAll(pageable);

        return CardDTO.CardPageResponse.builder()
                .content(page.getContent().stream()
                        .map(card -> toResponse(card, null))
                        .toList())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .last(page.isLast())
                .build();
    }

    /**
     * Blocks a card — typically due to fraud or theft.
     * Card remains in database for audit purposes.
     */
    @Transactional
    public CardDTO.CardResponse blockCard(Long cardId) {
        log.info("Blocking card — id: {}", cardId);

        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Card", "id", cardId));

        if (card.getStatus() == Card.CardStatus.BLOCKED) {
            throw new BusinessException("Card is already blocked");
        }

        if (card.getStatus() == Card.CardStatus.CANCELLED) {
            throw new BusinessException("Cannot block a cancelled card");
        }

        cardRepository.updateStatus(cardId, Card.CardStatus.BLOCKED);

        log.info("Card blocked successfully — id: {}", cardId);

        return CardDTO.CardResponse.builder()
                .id(card.getId())
                .cardIdentifier(card.getCardIdentifier())
                .status(Card.CardStatus.BLOCKED.name())
                .createdAt(card.getCreatedAt())
                .batchId(card.getBatch() != null ? card.getBatch().getId() : null)
                .message("Card blocked successfully")
                .build();
    }

    /**
     * Unblocks a previously blocked card.
     * Only BLOCKED cards can be unblocked — CANCELLED is permanent.
     */
    @Transactional
    public CardDTO.CardResponse unblockCard(Long cardId) {
        log.info("Unblocking card — id: {}", cardId);

        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Card", "id", cardId));

        if (card.getStatus() == Card.CardStatus.ACTIVE) {
            throw new BusinessException("Card is already active");
        }

        if (card.getStatus() == Card.CardStatus.CANCELLED) {
            throw new BusinessException("Cannot unblock a cancelled card — cancellation is permanent");
        }

        cardRepository.updateStatus(cardId, Card.CardStatus.ACTIVE);

        log.info("Card unblocked successfully — id: {}", cardId);

        return CardDTO.CardResponse.builder()
                .id(card.getId())
                .cardIdentifier(card.getCardIdentifier())
                .status(Card.CardStatus.ACTIVE.name())
                .createdAt(card.getCreatedAt())
                .batchId(card.getBatch() != null ? card.getBatch().getId() : null)
                .message("Card unblocked successfully")
                .build();
    }

    /**
     * Converts Card entity to CardResponse DTO.
     * Card number is NEVER included in the response.
     */
    private CardDTO.CardResponse toResponse(Card card, String message) {
        return CardDTO.CardResponse.builder()
                .id(card.getId())
                .cardIdentifier(card.getCardIdentifier())
                .status(card.getStatus() != null ? card.getStatus().name() : null)
                .createdAt(card.getCreatedAt())
                .batchId(card.getBatch() != null ? card.getBatch().getId() : null)
                .message(message)
                .build();
    }

    private User getCurrentUser() {
        return (User) SecurityContextHolder.getContext()
                .getAuthentication()
                .getPrincipal();
    }
}
