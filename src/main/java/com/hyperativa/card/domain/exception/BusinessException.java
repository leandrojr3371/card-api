package com.hyperativa.card.domain.exception;

/**
 * Thrown when a business rule is violated.
 * Maps to HTTP 409 Conflict or HTTP 422 Unprocessable Entity.
 * Examples: duplicate card, duplicate batch name, invalid TXT format.
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
