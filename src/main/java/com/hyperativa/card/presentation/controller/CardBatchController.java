package com.hyperativa.card.presentation.controller;

import com.hyperativa.card.application.service.CardBatchService;
import com.hyperativa.card.domain.entity.CardBatch;
import com.hyperativa.card.presentation.dto.CardDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@RestController
@RequestMapping("/api/v1/batches")
@RequiredArgsConstructor
@Tag(name = "Card Batches", description = "Endpoints for batch card processing via TXT file upload")
@SecurityRequirement(name = "bearerAuth")
public class CardBatchController {

    private final CardBatchService cardBatchService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "Upload batch TXT file",
            description = """
                    Accepts a TXT file in the proprietary format.
                    File is validated, a batch record is created,
                    and cards are processed asynchronously via Kafka.
                    Returns immediately — poll GET /batches/{id} for status.
                    """
    )
    public ResponseEntity<CardDTO.BatchResponse> uploadBatch(
            @RequestParam("file") MultipartFile file) {
        log.info("POST /api/v1/batches — file: {}, size: {} bytes",
                file.getOriginalFilename(), file.getSize());

        if (file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(cardBatchService.uploadBatchFile(file));
    }

    @GetMapping
    @Operation(
            summary = "List batches with pagination",
            description = """
                    Returns a paginated list of batches for audit and monitoring.
                    Optionally filter by status: PENDING, PROCESSING, COMPLETED, FAILED.
                    Default: page=0, size=20, sorted by createdAt descending.
                    """
    )
    public ResponseEntity<CardDTO.BatchPageResponse> getAllBatches(
            @Parameter(description = "Filter by status: PENDING, PROCESSING, COMPLETED, FAILED")
            @RequestParam(required = false) CardBatch.BatchStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        log.info("GET /api/v1/batches — page: {}, size: {}, status: {}", page, size, status);

        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "createdAt"));

        return ResponseEntity.ok(cardBatchService.getAllBatches(status, pageable));
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Get batch status",
            description = """
                    Returns the current processing status of a batch.
                    Status values: PENDING, PROCESSING, COMPLETED, FAILED.
                    Poll this endpoint to track async processing progress.
                    """
    )
    public ResponseEntity<CardDTO.BatchResponse> getBatchStatus(@PathVariable Long id) {
        log.info("GET /api/v1/batches/{} — checking status", id);
        return ResponseEntity.ok(cardBatchService.getBatchStatus(id));
    }
}
