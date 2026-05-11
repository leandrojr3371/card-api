package com.hyperativa.card.infrastructure.repository;

import com.hyperativa.card.domain.entity.CardBatch;
import com.hyperativa.card.domain.entity.CardBatch.BatchStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;


@Repository
public interface CardBatchRepository extends JpaRepository<CardBatch, Long> {

    Optional<CardBatch> findByBatchName(String batchName);

    boolean existsByBatchName(String batchName);

    Page<CardBatch> findAllByStatus(BatchStatus status, Pageable pageable);

    @Modifying
    @Query("UPDATE CardBatch b SET b.status = :status WHERE b.id = :id")
    void updateStatus(@Param("id") Long id, @Param("status") BatchStatus status);
}
