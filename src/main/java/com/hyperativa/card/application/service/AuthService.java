package com.hyperativa.card.application.service;

import com.hyperativa.card.domain.entity.User;
import com.hyperativa.card.domain.exception.BusinessException;
import com.hyperativa.card.infrastructure.repository.UserRepository;
import com.hyperativa.card.infrastructure.security.JwtService;
import com.hyperativa.card.presentation.dto.AuthDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AuthService — handles authentication and user registration.
 *
 * Login flow:
 * 1. AuthenticationManager validates username + password against DB
 * 2. JwtService generates a signed token
 * 3. Token returned to client — stored client-side (stateless)
 *
 * Register flow:
 * 1. Check if username already exists
 * 2. Hash the password with BCrypt
 * 3. Save user to database
 * 4. Return JWT token immediately — no need to login again
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;

    @Value("${security.jwt.expiration}")
    private long jwtExpiration;

    /**
     * Authenticates a user and returns a JWT token.
     * AuthenticationManager handles all validation — throws
     * BadCredentialsException if username or password is wrong.
     */
    @Transactional(readOnly = true)
    public AuthDTO.AuthResponse login(AuthDTO.LoginRequest request) {
        log.info("Login attempt for user: {}", request.getUsername());

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(),
                        request.getPassword()
                )
        );

        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new BusinessException("User not found"));

        String token = jwtService.generateToken(user);

        log.info("User '{}' logged in successfully", user.getUsername());

        return AuthDTO.AuthResponse.builder()
                .token(token)
                .username(user.getUsername())
                .role(user.getRole())
                .expiresIn(jwtExpiration)
                .build();
    }

    /**
     * Registers a new user and returns a JWT token.
     * Password is hashed with BCrypt before storing.
     */
    @Transactional
    public AuthDTO.AuthResponse register(AuthDTO.RegisterRequest request) {
        log.info("Register attempt for username: {}", request.getUsername());

        if (userRepository.existsByUsername(request.getUsername())) {
            throw new BusinessException("Username already exists: " + request.getUsername());
        }

        User user = User.builder()
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword())) // BCrypt hash
                .role("USER")
                .active(true)
                .build();

        userRepository.save(user);

        String token = jwtService.generateToken(user);

        log.info("User '{}' registered successfully", user.getUsername());

        return AuthDTO.AuthResponse.builder()
                .token(token)
                .username(user.getUsername())
                .role(user.getRole())
                .expiresIn(jwtExpiration)
                .build();
    }
}
