-- V1__create_users_table.sql
-- Users table for authentication
-- Stores credentials for JWT token generation

CREATE TABLE users (
    id         BIGINT          NOT NULL AUTO_INCREMENT,
    username   VARCHAR(100)    NOT NULL,
    password   VARCHAR(255)    NOT NULL,  -- BCrypt hashed password
    role       VARCHAR(50)     NOT NULL DEFAULT 'USER',
    active     BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_username UNIQUE (username)
);
