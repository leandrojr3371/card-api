package com.hyperativa.card.application.parser;

import com.hyperativa.card.domain.exception.InvalidFileException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * TxtFileParser — parses the proprietary TXT file format.
 *
 * File format:
 * Header: [01-29]NAME  [30-37]DATE  [38-45]BATCH  [46-51]QTY
 * Cards:  [01-01]ID  [02-07]SEQ  [08-26]CARD_NUMBER
 * Footer: [01-08]BATCH  [09-14]QTY
 *
 * Example:
 * DESAFIO-HYPERATIVA           20180524LOTE0001000010
 * C2     4456897999999999
 * C1     4456897922969999
 * LOTE0001000010
 */
@Slf4j
@Component
public class TxtFileParser {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");

    @lombok.Value
    public static class ParsedFile {
        String batchName;
        LocalDate batchDate;
        int totalCards;
        List<ParsedCard> cards;
    }

    @lombok.Value
    public static class ParsedCard {
        String identifier; // C1, C2, C3...
        String cardNumber; // raw card number
    }

    /**
     * Parses the TXT file and returns structured data.
     * Validates header, card lines, and footer format.
     *
     * @param inputStream file input stream
     * @return ParsedFile with all extracted data
     * @throws InvalidFileException if file format is invalid
     */
    public ParsedFile parse(InputStream inputStream) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {

            List<String> lines = reader.lines()
                    .map(String::trim)
                    .filter(line -> !line.isEmpty())
                    .toList();

            if (lines.size() < 2) {
                throw new InvalidFileException("File must contain at least a header and footer");
            }

            // Parse header — first line
            String headerLine = lines.get(0);
            ParsedHeader header = parseHeader(headerLine);

            // Parse footer — last line
            String footerLine = lines.get(lines.size() - 1);
            validateFooter(footerLine, header.batchName());

            // Parse card lines — everything between header and footer
            List<ParsedCard> cards = new ArrayList<>();
            for (int i = 1; i < lines.size() - 1; i++) {
                String line = lines.get(i);
                if (!line.isBlank()) {
                    cards.add(parseCardLine(line, i + 1));
                }
            }

            log.info("Parsed file — batch: {}, date: {}, cards: {}",
                    header.batchName(), header.date(), cards.size());

            return new ParsedFile(
                    header.batchName(),
                    header.date(),
                    cards.size(),
                    cards
            );

        } catch (InvalidFileException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to parse TXT file: {}", e.getMessage());
            throw new InvalidFileException("Failed to parse file: " + e.getMessage());
        }
    }

    /**
     * Parses the header line.
     * Format: [01-29]NAME  [30-37]DATE  [38-45]BATCH  [46-51]QTY
     */
    private ParsedHeader parseHeader(String line) {
        if (line.length() < 45) {
            throw new InvalidFileException(
                "Invalid header format — line too short: " + line.length() + " chars");
        }

        try {
            String dateStr = line.substring(29, 37).trim();
            String batchName = line.substring(37, 45).trim();

            LocalDate date = LocalDate.parse(dateStr, DATE_FORMATTER);

            return new ParsedHeader(batchName, date);

        } catch (Exception e) {
            throw new InvalidFileException("Invalid header format: " + e.getMessage());
        }
    }

    /**
     * Validates the footer line contains the expected batch name.
     */
    private void validateFooter(String line, String expectedBatchName) {
        if (!line.startsWith(expectedBatchName)) {
            throw new InvalidFileException(
                "Footer batch name mismatch. Expected: " + expectedBatchName
                + ", Found: " + line.substring(0, Math.min(8, line.length())));
        }
    }

    /**
     * Parses a card line.
     * Format: [01-01]IDENTIFIER  [02-07]SEQ  [08-26]CARD_NUMBER
     */
    private ParsedCard parseCardLine(String line, int lineNumber) {
        if (line.length() < 8) {
            throw new InvalidFileException(
                "Invalid card line at line " + lineNumber + ": too short");
        }

        try {
            // Identifier is the first character(s) before spaces — e.g. "C2"
            String[] parts = line.trim().split("\\s+");
            if (parts.length < 2) {
                throw new InvalidFileException(
                    "Invalid card line at line " + lineNumber + ": missing card number");
            }

            String identifier = parts[0].trim();   // C1, C2...
            String cardNumber = parts[parts.length - 1].trim(); // last part is card number

            if (cardNumber.isBlank()) {
                throw new InvalidFileException(
                    "Empty card number at line " + lineNumber);
            }

            return new ParsedCard(identifier, cardNumber);

        } catch (InvalidFileException e) {
            throw e;
        } catch (Exception e) {
            throw new InvalidFileException(
                "Failed to parse card at line " + lineNumber + ": " + e.getMessage());
        }
    }

    private record ParsedHeader(String batchName, LocalDate date) {}
}
