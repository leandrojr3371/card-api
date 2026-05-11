package com.hyperativa.card.infrastructure.storage;

import com.hyperativa.card.domain.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * FileStorageService — persists uploaded TXT files to disk.
 *
 * Why persist files?
 * - Kafka consumer processes asynchronously — file must exist when consumer runs
 * - If consumer crashes and retries, file must still be available
 * - Decouples file upload from file processing — true async architecture
 *
 * In production: replace with AWS S3, Google Cloud Storage, or Azure Blob Storage
 */
@Slf4j
@Service
public class FileStorageService {

    private final Path storageLocation;

    public FileStorageService(
            @Value("${file.storage.location:uploads}") String storageLocation) {
        this.storageLocation = Paths.get(storageLocation).toAbsolutePath().normalize();
        createStorageDirectory();
    }

    /**
     * Saves uploaded file to disk.
     * File is named after the batch ID for easy retrieval.
     *
     * @param file    uploaded multipart file
     * @param batchId batch identifier — used as filename
     * @return path where file was saved
     */
    public Path save(MultipartFile file, Long batchId) {
        String filename = "batch-" + batchId + ".txt";
        Path targetPath = storageLocation.resolve(filename);

        try (InputStream inputStream = file.getInputStream()) {
            Files.copy(inputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
            log.info("File saved — batch: {}, path: {}", batchId, targetPath);
            return targetPath;
        } catch (IOException e) {
            log.error("Failed to save file for batch {}: {}", batchId, e.getMessage());
            throw new BusinessException("Failed to store file: " + e.getMessage());
        }
    }

    /**
     * Loads a previously saved batch file as InputStream.
     * Used by Kafka consumer to re-parse the file.
     *
     * @param batchId batch identifier
     * @return InputStream of the file
     */
    public InputStream load(Long batchId) {
        String filename = "batch-" + batchId + ".txt";
        Path filePath = storageLocation.resolve(filename);

        try {
            if (!Files.exists(filePath)) {
                throw new BusinessException("File not found for batch: " + batchId);
            }
            log.info("Loading file for batch: {}", batchId);
            return Files.newInputStream(filePath);
        } catch (IOException e) {
            log.error("Failed to load file for batch {}: {}", batchId, e.getMessage());
            throw new BusinessException("Failed to load file: " + e.getMessage());
        }
    }

    /**
     * Deletes file after successful processing.
     * Keeps disk clean — files are only needed during processing.
     *
     * @param batchId batch identifier
     */
    public void delete(Long batchId) {
        String filename = "batch-" + batchId + ".txt";
        Path filePath = storageLocation.resolve(filename);

        try {
            Files.deleteIfExists(filePath);
            log.info("File deleted after processing — batch: {}", batchId);
        } catch (IOException e) {
            log.warn("Failed to delete file for batch {}: {}", batchId, e.getMessage());
        }
    }

    /**
     * Creates storage directory if it doesn't exist.
     */
    private void createStorageDirectory() {
        try {
            Files.createDirectories(storageLocation);
            log.info("Storage directory ready: {}", storageLocation);
        } catch (IOException e) {
            throw new RuntimeException("Could not create storage directory: " + storageLocation, e);
        }
    }
}
