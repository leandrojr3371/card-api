package com.hyperativa.card.application.service;

import com.hyperativa.card.application.parser.TxtFileParser;
import com.hyperativa.card.domain.entity.CardBatch;
import com.hyperativa.card.domain.entity.User;
import com.hyperativa.card.domain.exception.BusinessException;
import com.hyperativa.card.infrastructure.repository.CardBatchRepository;
import com.hyperativa.card.infrastructure.repository.CardRepository;
import com.hyperativa.card.infrastructure.security.EncryptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * CardBatchProcessor — transactional processing of batch cards.
 *
 * Uses INSERT IGNORE for card-level idempotency:
 * - Returns 1 if card was inserted
 * - Returns 0 if duplicate was silently skipped
 *
 * No manual counters needed — the database handles duplicates.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CardBatchProcessor {

    private final CardBatchRepository cardBatchRepository;
    private final CardRepository cardRepository;
    private final EncryptionService encryptionService;

    @Transactional
    public void process(Long batchId, List<TxtFileParser.ParsedCard> parsedCards, User user) {
        try {
            cardBatchRepository.updateStatus(batchId, CardBatch.BatchStatus.PROCESSING);

            CardBatch batch = cardBatchRepository.findById(batchId)
                    .orElseThrow(() -> new BusinessException("Batch not found: " + batchId));

            int inserted = 0;
            int skipped = 0;

            for (TxtFileParser.ParsedCard parsedCard : parsedCards) {
                String cardHash = encryptionService.hash(parsedCard.getCardNumber());
                String encryptedCard = encryptionService.encrypt(parsedCard.getCardNumber());

                int result = cardRepository.insertIgnoreDuplicate(
                        batch.getId(),
                        cardHash,
                        parsedCard.getIdentifier(),
                        encryptedCard,
                        LocalDateTime.now(),
                        user.getId()
                );

                if (result == 1) {
                    inserted++;
                } else {
                    skipped++;
                    log.warn("Duplicate card skipped — identifier: {}", parsedCard.getIdentifier());
                }
            }

            cardBatchRepository.updateStatus(batchId, CardBatch.BatchStatus.COMPLETED);

            log.info("Batch {} completed — inserted: {}, skipped: {}",
                    batchId, inserted, skipped);

        } catch (Exception e) {
            log.error("Batch {} processing failed: {}", batchId, e.getMessage(), e);
            cardBatchRepository.updateStatus(batchId, CardBatch.BatchStatus.FAILED);
            throw e;
        }
    }
}
