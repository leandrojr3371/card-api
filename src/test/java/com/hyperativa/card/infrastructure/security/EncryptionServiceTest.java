package com.hyperativa.card.infrastructure.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * EncryptionServiceTest — unit tests for AES-256 encryption and SHA-256 hashing.
 *
 * Why AssertJ instead of JUnit assertions?
 * - More readable: assertThat(result).isEqualTo(expected)
 * - Better error messages on failure
 * - Fluent API — chain multiple assertions
 */
@DisplayName("EncryptionService Tests")
class EncryptionServiceTest {

    private EncryptionService encryptionService;

    private static final String SECRET_KEY = "1234567890abcdef1234567890abcdef"; // 32 chars
    private static final String CARD_NUMBER = "4456897999999999";

    @BeforeEach
    void setUp() {
        encryptionService = new EncryptionService(SECRET_KEY);
    }

    @Test
    @DisplayName("Should encrypt card number successfully")
    void shouldEncryptCardNumber() {
        String encrypted = encryptionService.encrypt(CARD_NUMBER);

        assertThat(encrypted)
                .isNotNull()
                .isNotBlank()
                .isNotEqualTo(CARD_NUMBER);
    }

    @Test
    @DisplayName("Should decrypt card number back to original")
    void shouldDecryptCardNumber() {
        String encrypted = encryptionService.encrypt(CARD_NUMBER);
        String decrypted = encryptionService.decrypt(encrypted);

        assertThat(decrypted).isEqualTo(CARD_NUMBER);
    }

    @Test
    @DisplayName("Should produce different ciphertext for same input due to random IV")
    void shouldProduceDifferentCiphertextForSameInput() {
        String encrypted1 = encryptionService.encrypt(CARD_NUMBER);
        String encrypted2 = encryptionService.encrypt(CARD_NUMBER);

        assertThat(encrypted1).isNotEqualTo(encrypted2);

        assertThat(encryptionService.decrypt(encrypted1)).isEqualTo(CARD_NUMBER);
        assertThat(encryptionService.decrypt(encrypted2)).isEqualTo(CARD_NUMBER);
    }

    @Test
    @DisplayName("Should encrypt different card numbers to different ciphertext")
    void shouldEncryptDifferentCards() {
        String card1 = "4456897999999999";
        String card2 = "4456897922969999";

        String encrypted1 = encryptionService.encrypt(card1);
        String encrypted2 = encryptionService.encrypt(card2);

        assertThat(encrypted1).isNotEqualTo(encrypted2);
    }

    @Test
    @DisplayName("Should generate SHA-256 hash successfully")
    void shouldGenerateHash() {
        String hash = encryptionService.hash(CARD_NUMBER);

        assertThat(hash)
                .isNotNull()
                .isNotBlank()
                .hasSize(64) // SHA-256 always produces 64 hex chars
                .isNotEqualTo(CARD_NUMBER);
    }

    @Test
    @DisplayName("Should generate same hash for same input — deterministic")
    void shouldGenerateSameHashForSameInput() {
        String hash1 = encryptionService.hash(CARD_NUMBER);
        String hash2 = encryptionService.hash(CARD_NUMBER);

        assertThat(hash1).isEqualTo(hash2);
    }

    @Test
    @DisplayName("Should generate different hash for different input")
    void shouldGenerateDifferentHashForDifferentInput() {
        String hash1 = encryptionService.hash("4456897999999999");
        String hash2 = encryptionService.hash("4456897922969999");

        assertThat(hash1).isNotEqualTo(hash2);
    }

    @Test
    @DisplayName("Should trim whitespace before hashing — consistent lookup")
    void shouldTrimWhitespaceBeforeHashing() {
        String hash1 = encryptionService.hash(CARD_NUMBER);
        String hash2 = encryptionService.hash("  " + CARD_NUMBER + "  ");

        assertThat(hash1).isEqualTo(hash2);
    }
}
