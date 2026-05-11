package com.hyperativa.card.presentation.controller;

import com.hyperativa.card.application.service.CardService;
import com.hyperativa.card.domain.entity.Card;
import com.hyperativa.card.presentation.dto.CardDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Slf4j
@Validated
@RestController
@RequestMapping("/api/v1/cards")
@RequiredArgsConstructor
@Tag(name = "Cards", description = "Endpoints for card management — card numbers never returned (PCI-DSS)")
@SecurityRequirement(name = "bearerAuth")
public class CardController {

    private final CardService cardService;

    @PostMapping
    @Operation(
            summary = "Insert a single card",
            description = "Encrypts and stores a card number. Returns the unique system identifier."
    )
    public ResponseEntity<CardDTO.CardResponse> insertCard(
            @Valid @RequestBody CardDTO.SingleCardRequest request) {
        log.info("POST /api/v1/cards — inserting single card");
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cardService.insertCard(request));
    }

    @GetMapping
    @Operation(
            summary = "List cards with pagination",
            description = """
                    Returns a paginated list of cards.
                    Optionally filter by status: ACTIVE, BLOCKED, CANCELLED.
                    Card numbers are never returned — only metadata.
                    Default: page=0, size=20, sorted by createdAt descending.
                    """
    )
    public ResponseEntity<CardDTO.CardPageResponse> getCards(
            @Parameter(description = "Filter by status: ACTIVE, BLOCKED, CANCELLED")
            @RequestParam(required = false) Card.CardStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        log.info("GET /api/v1/cards — page: {}, size: {}, status: {}", page, size, status);

        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "createdAt"));

        return ResponseEntity.ok(cardService.getCards(status, pageable));
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Get a card by ID",
            description = """
                    Returns a single card by its unique identifier.
                    Card number is never returned — only metadata and status.
                    """
    )
    public ResponseEntity<CardDTO.CardResponse> getCard(@PathVariable Long id) {
        log.info("GET /api/v1/cards/{} — getting card", id);
        return ResponseEntity.ok(cardService.getCard(id));
    }

    @PostMapping("/lookup")
    @Operation(
            summary = "Look up a card by number",
            description = """
                    Checks if a card number exists and returns its status.
                    
                    Why POST instead of GET?
                    Sending card numbers as query parameters exposes them in server logs,
                    load balancer logs, and browser history — violating PCI-DSS Requirement 4.2.
                    POST body is not logged by default, keeping card numbers protected.
                    
                    This is the core endpoint for payment authorization systems.
                    Status values: ACTIVE, BLOCKED, CANCELLED.
                    """
    )
    public ResponseEntity<CardDTO.LookupResponse> lookupCard(
            @Valid @RequestBody CardDTO.LookupRequest request) {
        log.info("POST /api/v1/cards/lookup — performing secure card lookup");
        return ResponseEntity.ok(cardService.lookupCard(request.getCardNumber()));
    }

    @PatchMapping("/{id}/block")
    @Operation(
            summary = "Block a card",
            description = """
                    Blocks a card due to fraud, theft, or security concerns.
                    Card remains in the database for audit purposes (PCI-DSS compliance).
                    Only ACTIVE cards can be blocked.
                    """
    )
    public ResponseEntity<CardDTO.CardResponse> blockCard(@PathVariable Long id) {
        log.info("PATCH /api/v1/cards/{}/block — blocking card", id);
        return ResponseEntity.ok(cardService.blockCard(id));
    }

    @PatchMapping("/{id}/unblock")
    @Operation(
            summary = "Unblock a card",
            description = """
                    Unblocks a previously blocked card, restoring it to ACTIVE status.
                    Only BLOCKED cards can be unblocked.
                    CANCELLED cards cannot be unblocked — cancellation is permanent.
                    """
    )
    public ResponseEntity<CardDTO.CardResponse> unblockCard(@PathVariable Long id) {
        log.info("PATCH /api/v1/cards/{}/unblock — unblocking card", id);
        return ResponseEntity.ok(cardService.unblockCard(id));
    }
}
