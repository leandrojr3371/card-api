package com.hyperativa.card.infrastructure.repository;

import com.hyperativa.card.domain.entity.Card;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface CardRepository extends JpaRepository<Card, Long> {

    Optional<Card> findByCardHash(String cardHash);

    boolean existsByCardHash(String cardHash);

    Page<Card> findAllByStatus(Card.CardStatus status, Pageable pageable);

    /**
     * Insert card using MySQL INSERT IGNORE.
     * Silently skips if card_hash already exists.
     * Returns 1 if inserted, 0 if duplicate skipped.
     */
    @Modifying
    @Query(value = """
            INSERT IGNORE INTO cards
            (batch_id, card_hash, card_identifier, card_number, created_at, created_by, status)
            VALUES (:batchId, :cardHash, :cardIdentifier, :cardNumber, :createdAt, :createdBy, 'ACTIVE')
            """, nativeQuery = true)
    int insertIgnoreDuplicate(
            @Param("batchId") Long batchId,
            @Param("cardHash") String cardHash,
            @Param("cardIdentifier") String cardIdentifier,
            @Param("cardNumber") String cardNumber,
            @Param("createdAt") LocalDateTime createdAt,
            @Param("createdBy") Long createdBy
    );

    @Modifying
    @Query("UPDATE Card c SET c.status = :status WHERE c.id = :id")
    void updateStatus(@Param("id") Long id, @Param("status") Card.CardStatus status);
}
