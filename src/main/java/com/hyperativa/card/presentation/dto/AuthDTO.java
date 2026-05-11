package com.hyperativa.card.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;

public class AuthDTO {

    @Getter
    @Builder
    public static class LoginRequest {

        @NotBlank(message = "Username is required")
        private final String username;

        @NotBlank(message = "Password is required")
        private final String password;
    }

    @Getter
    @Builder
    public static class RegisterRequest {

        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 100, message = "Username must be between 3 and 100 characters")
        private final String username;

        @NotBlank(message = "Password is required")
        @Size(min = 6, message = "Password must be at least 6 characters")
        private final String password;
    }

    @Getter
    @Builder
    public static class AuthResponse {
        private final String token;
        private final String username;
        private final String role;
        private final long expiresIn; // milliseconds
    }
}
