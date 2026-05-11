package com.hyperativa.card.application.service;

import com.hyperativa.card.application.parser.TxtFileParser;
import com.hyperativa.card.domain.entity.CardBatch;
import com.hyperativa.card.domain.entity.User;
import com.hyperativa.card.domain.exception.BusinessException;
import com.hyperativa.card.domain.exception.ResourceNotFoundException;
import com.hyperativa.card.infrastructure.repository.CardBatchRepository;
import com.hyperativa.card.infrastructure.storage.FileStorageService;
import com.hyperativa.card.presentation.dto.CardDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * CardBatchService — handles TXT file upload and batch management.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CardBatchService {

    private final CardBatchRepository cardBatchRepository;
    private final TxtFileParser txtFileParser;
    private final FileStorageService fileStorageService;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Value("${kafka.topics.card-batch}")
    private String cardBatchTopic;

    /**
     * Receives TXT file, creates batch record,
     * persists file to disk, and publishes to Kafka.
     * Returns immediately — processing is async.
     */
    @Transactional
    public CardDTO.BatchResponse uploadBatchFile(MultipartFile file) {
        log.info("Received batch file: {}", file.getOriginalFilename());

        try {
            TxtFileParser.ParsedFile parsedFile = txtFileParser.parse(file.getInputStream());

            if (cardBatchRepository.existsByBatchName(parsedFile.getBatchName())) {
                throw new BusinessException(
                        "Batch already processed: " + parsedFile.getBatchName());
            }

            User currentUser = getCurrentUser();

            CardBatch batch = CardBatch.builder()
                    .batchName(parsedFile.getBatchName())
                    .batchDate(parsedFile.getBatchDate())
                    .totalCards(parsedFile.getTotalCards())
                    .createdBy(currentUser)
                    .build();

            CardBatch savedBatch = cardBatchRepository.save(batch);

            fileStorageService.save(file, savedBatch.getId());
            kafkaTemplate.send(cardBatchTopic, savedBatch.getId().toString());

            log.info("Batch '{}' created with id: {} — published to Kafka",
                    parsedFile.getBatchName(), savedBatch.getId());

            return toResponse(savedBatch, "File received and queued for processing");

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to process batch file: {}", e.getMessage(), e);
            throw new BusinessException("Failed to process file: " + e.getMessage());
        }
    }

    /**
     * Returns paginated list of batches for audit and monitoring.
     * Optionally filter by status.
     * Never loads all records into memory — database handles pagination.
     */
    @Transactional(readOnly = true)
    public CardDTO.BatchPageResponse getAllBatches(CardBatch.BatchStatus status, Pageable pageable) {
        log.info("Listing batches — status filter: {}, page: {}, size: {}",
                status, pageable.getPageNumber(), pageable.getPageSize());

        Page<CardBatch> page = status != null
                ? cardBatchRepository.findAllByStatus(status, pageable)
                : cardBatchRepository.findAll(pageable);

        return CardDTO.BatchPageResponse.builder()
                .content(page.getContent().stream()
                        .map(batch -> toResponse(batch, null))
                        .toList())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .last(page.isLast())
                .build();
    }

    /**
     * Returns current batch processing status.
     */
    @Transactional(readOnly = true)
    public CardDTO.BatchResponse getBatchStatus(Long batchId) {
        CardBatch batch = cardBatchRepository.findById(batchId)
                .orElseThrow(() -> new ResourceNotFoundException("Batch", "id", batchId));

        return toResponse(batch, "Batch status retrieved successfully");
    }

    private CardDTO.BatchResponse toResponse(CardBatch batch, String message) {
        return CardDTO.BatchResponse.builder()
                .id(batch.getId())
                .batchName(batch.getBatchName())
                .status(batch.getStatus().name())
                .totalCards(batch.getTotalCards())
                .createdAt(batch.getCreatedAt())
                .message(message)
                .build();
    }

    private User getCurrentUser() {
        return (User) SecurityContextHolder.getContext()
                .getAuthentication()
                .getPrincipal();
    }
}
