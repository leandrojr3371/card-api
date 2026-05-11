package com.hyperativa.card.application.service;

import com.hyperativa.card.domain.entity.User;
import com.hyperativa.card.domain.exception.BusinessException;
import com.hyperativa.card.infrastructure.repository.UserRepository;
import com.hyperativa.card.infrastructure.security.JwtService;
import com.hyperativa.card.presentation.dto.AuthDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * AuthServiceTest — unit tests for authentication service.
 */
@DisplayName("AuthService Tests")
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtService jwtService;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthService authService;

    private static final String USERNAME = "testuser";
    private static final String PASSWORD = "password123";
    private static final String HASHED_PASSWORD = "$2a$10$hashedpassword";
    private static final String JWT_TOKEN = "eyJhbGciOiJIUzI1NiJ9.token";

    @Test
    @DisplayName("Should login successfully and return JWT token")
    void shouldLoginSuccessfully() {
        User user = buildUser();

        when(userRepository.findByUsername(USERNAME)).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn(JWT_TOKEN);

        AuthDTO.LoginRequest request = AuthDTO.LoginRequest.builder()
                .username(USERNAME)
                .password(PASSWORD)
                .build();

        AuthDTO.AuthResponse response = authService.login(request);

        assertThat(response).isNotNull();
        assertThat(response.getToken()).isEqualTo(JWT_TOKEN);
        assertThat(response.getUsername()).isEqualTo(USERNAME);
        assertThat(response.getRole()).isEqualTo("USER");

        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
        verify(jwtService).generateToken(user);
    }

    @Test
    @DisplayName("Should throw BadCredentialsException for invalid credentials")
    void shouldThrowForInvalidCredentials() {
        AuthDTO.LoginRequest request = AuthDTO.LoginRequest.builder()
                .username(USERNAME)
                .password("wrongpassword")
                .build();

        doThrow(new BadCredentialsException("Invalid credentials"))
                .when(authenticationManager).authenticate(any());

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsException.class);

        verify(jwtService, never()).generateToken(any());
    }

    @Test
    @DisplayName("Should register new user successfully")
    void shouldRegisterSuccessfully() {
        AuthDTO.RegisterRequest request = AuthDTO.RegisterRequest.builder()
                .username(USERNAME)
                .password(PASSWORD)
                .build();

        User savedUser = buildUser();

        when(userRepository.existsByUsername(USERNAME)).thenReturn(false);
        when(passwordEncoder.encode(PASSWORD)).thenReturn(HASHED_PASSWORD);
        when(userRepository.save(any(User.class))).thenReturn(savedUser);
        when(jwtService.generateToken(any(User.class))).thenReturn(JWT_TOKEN);

        AuthDTO.AuthResponse response = authService.register(request);

        assertThat(response).isNotNull();
        assertThat(response.getToken()).isEqualTo(JWT_TOKEN);
        assertThat(response.getUsername()).isEqualTo(USERNAME);

        verify(passwordEncoder).encode(PASSWORD);
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw BusinessException when username already exists")
    void shouldThrowWhenUsernameAlreadyExists() {
        AuthDTO.RegisterRequest request = AuthDTO.RegisterRequest.builder()
                .username(USERNAME)
                .password(PASSWORD)
                .build();

        when(userRepository.existsByUsername(USERNAME)).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Username already exists");

        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    @DisplayName("Should hash password before saving — never store plain text")
    void shouldHashPasswordBeforeSaving() {
        AuthDTO.RegisterRequest request = AuthDTO.RegisterRequest.builder()
                .username(USERNAME)
                .password(PASSWORD)
                .build();

        when(userRepository.existsByUsername(USERNAME)).thenReturn(false);
        when(passwordEncoder.encode(PASSWORD)).thenReturn(HASHED_PASSWORD);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(any())).thenReturn(JWT_TOKEN);

        authService.register(request);

        verify(passwordEncoder).encode(PASSWORD);
        verify(userRepository).save(argThat(user ->
                user.getPassword().equals(HASHED_PASSWORD) // hashed, not plain
        ));
    }

    private User buildUser() {
        return User.builder()
                .id(1L)
                .username(USERNAME)
                .password(HASHED_PASSWORD)
                .role("USER")
                .active(true)
                .build();
    }
}
