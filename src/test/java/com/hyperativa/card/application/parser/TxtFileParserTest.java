package com.hyperativa.card.application.parser;

import com.hyperativa.card.domain.exception.InvalidFileException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;

/**
 * TxtFileParserTest — unit tests for the proprietary TXT file parser.
 * No Spring context needed — pure unit test, fast execution.
 */
@DisplayName("TxtFileParser Tests")
class TxtFileParserTest {

    private TxtFileParser parser;

    private static final String VALID_FILE = """
            DESAFIO-HYPERATIVA           20180524LOTE0001000010
            C2     4456897999999999
            C1     4456897922969999
            C3     4456897999999998
            LOTE0001000010
            """;

    @BeforeEach
    void setUp() {
        parser = new TxtFileParser();
    }

    // ===== HAPPY PATH TESTS =====

    @Test
    @DisplayName("Should parse valid file successfully")
    void shouldParseValidFile() {
        TxtFileParser.ParsedFile result = parser.parse(toStream(VALID_FILE));

        assertThat(result).isNotNull();
        assertThat(result.getBatchName()).isEqualTo("LOTE0001");
        assertThat(result.getBatchDate()).isEqualTo(LocalDate.of(2018, 5, 24));
        assertThat(result.getCards()).hasSize(3);
        assertThat(result.getTotalCards()).isEqualTo(3);
    }

    @Test
    @DisplayName("Should parse card identifiers correctly")
    void shouldParseCardIdentifiers() {
        TxtFileParser.ParsedFile result = parser.parse(toStream(VALID_FILE));

        assertThat(result.getCards())
                .extracting(TxtFileParser.ParsedCard::getIdentifier)
                .containsExactly("C2", "C1", "C3");
    }

    @Test
    @DisplayName("Should parse card numbers correctly")
    void shouldParseCardNumbers() {
        TxtFileParser.ParsedFile result = parser.parse(toStream(VALID_FILE));

        assertThat(result.getCards())
                .extracting(TxtFileParser.ParsedCard::getCardNumber)
                .containsExactly(
                        "4456897999999999",
                        "4456897922969999",
                        "4456897999999998"
                );
    }

    // ===== VALIDATION TESTS =====

    @Test
    @DisplayName("Should throw InvalidFileException for empty file")
    void shouldThrowForEmptyFile() {
        assertThatThrownBy(() -> parser.parse(toStream("")))
                .isInstanceOf(InvalidFileException.class)
                .hasMessageContaining("at least a header and footer");
    }

    @Test
    @DisplayName("Should throw InvalidFileException for invalid header format")
    void shouldThrowForInvalidHeader() {
        String invalidFile = """
                SHORT
                C1     4456897999999999
                LOTE0001000010
                """;

        assertThatThrownBy(() -> parser.parse(toStream(invalidFile)))
                .isInstanceOf(InvalidFileException.class);
    }

    @Test
    @DisplayName("Should throw InvalidFileException for footer mismatch")
    void shouldThrowForFooterMismatch() {
        String mismatchFile = """
                DESAFIO-HYPERATIVA           20180524LOTE0001000010
                C1     4456897999999999
                LOTE0002000001
                """;

        assertThatThrownBy(() -> parser.parse(toStream(mismatchFile)))
                .isInstanceOf(InvalidFileException.class)
                .hasMessageContaining("mismatch");
    }

    @Test
    @DisplayName("Should throw InvalidFileException for card line without card number")
    void shouldThrowForCardLineWithoutNumber() {
        String invalidCard = """
                DESAFIO-HYPERATIVA           20180524LOTE0001000010
                C1
                LOTE0001000001
                """;

        assertThatThrownBy(() -> parser.parse(toStream(invalidCard)))
                .isInstanceOf(InvalidFileException.class);
    }

    @Test
    @DisplayName("Should handle file with single card")
    void shouldHandleFileWithSingleCard() {
        String singleCard = """
                DESAFIO-HYPERATIVA           20180524LOTE0001000001
                C1     4456897999999999
                LOTE0001000001
                """;

        TxtFileParser.ParsedFile result = parser.parse(toStream(singleCard));

        assertThat(result.getCards()).hasSize(1);
        assertThat(result.getCards().getFirst().getCardNumber()).isEqualTo("4456897999999999");
    }

    // ===== HELPER =====

    private InputStream toStream(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }
}
