package com.hyperativa.card.domain.exception;

/**
 * Thrown when the uploaded TXT file has an invalid format.
 * Maps to HTTP 400 Bad Request.
 * Examples: missing header, missing footer, invalid line format.
 */
public class InvalidFileException extends RuntimeException {

    public InvalidFileException(String message) {
        super(message);
    }
}
