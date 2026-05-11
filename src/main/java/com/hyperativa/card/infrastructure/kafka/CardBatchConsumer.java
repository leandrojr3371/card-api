package com.hyperativa.card.infrastructure.kafka;

import com.hyperativa.card.application.parser.TxtFileParser;
import com.hyperativa.card.application.service.CardBatchProcessor;
import com.hyperativa.card.domain.entity.CardBatch;
import com.hyperativa.card.domain.entity.User;
import com.hyperativa.card.infrastructure.repository.CardBatchRepository;
import com.hyperativa.card.infrastructure.repository.UserRepository;
import com.hyperativa.card.infrastructure.storage.FileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.io.InputStream;

/**
 * CardBatchConsumer — Kafka consumer for async batch processing.
 *
 * Idempotency pattern (from article):
 * 1. Receive batchId from Kafka topic
 * 2. Check if batch status is PENDING — if not, skip (already processed)
 * 3. Load file from disk — re-parse
 * 4. Process cards with INSERT IGNORE
 * 5. Update status to COMPLETED or FAILED
 * 6. Delete file from disk
 *
 * Why this is safe for retries:
 * - Kafka at-least-once: same message can arrive multiple times
 * - Status check ensures idempotency — PROCESSING/COMPLETED batches are skipped
 * - INSERT IGNORE ensures card-level idempotency
 * - File persisted on disk — available even after consumer restart
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CardBatchConsumer {

    private final CardBatchRepository cardBatchRepository;
    private final CardBatchProcessor cardBatchProcessor;
    private final FileStorageService fileStorageService;
    private final TxtFileParser txtFileParser;
    private final UserRepository userRepository;

    @KafkaListener(
            topics = "${kafka.topics.card-batch}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void consume(String message) {
        log.info("Kafka message received — batchId: {}", message);

        try {
            Long batchId = Long.parseLong(message);

            CardBatch batch = cardBatchRepository.findById(batchId)
                    .orElseThrow(() -> new RuntimeException("Batch not found: " + batchId));

            if (batch.getStatus() != CardBatch.BatchStatus.PENDING) {
                log.warn("Batch {} already has status {} — skipping (idempotent)",
                        batchId, batch.getStatus());
                return;
            }

            InputStream fileStream = fileStorageService.load(batchId);
            TxtFileParser.ParsedFile parsedFile = txtFileParser.parse(fileStream);

            User createdBy = batch.getCreatedBy();
            cardBatchProcessor.process(batchId, parsedFile.getCards(), createdBy);

            fileStorageService.delete(batchId);

            log.info("Batch {} processed successfully by Kafka consumer", batchId);

        } catch (Exception e) {
            log.error("Kafka consumer failed for message '{}': {}", message, e.getMessage(), e);
        }
    }
}
