package com.hyperativa.card.application.service;

import com.hyperativa.card.domain.entity.Card;
import com.hyperativa.card.domain.entity.User;
import com.hyperativa.card.domain.exception.BusinessException;
import com.hyperativa.card.domain.exception.ResourceNotFoundException;
import com.hyperativa.card.infrastructure.repository.CardRepository;
import com.hyperativa.card.infrastructure.security.EncryptionService;
import com.hyperativa.card.presentation.dto.CardDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * CardServiceTest — unit tests for CardService.
 * Uses Mockito to mock dependencies — no Spring context, no database.
 * Fast, isolated, focused on business logic only.
 * SecurityContext is only mocked in tests that need the authenticated user
 * (insertCard) — not in lookup, block, or unblock tests.
 */
@DisplayName("CardService Tests")
@ExtendWith(MockitoExtension.class)
class CardServiceTest {

    @Mock
    private CardRepository cardRepository;

    @Mock
    private EncryptionService encryptionService;

    @Mock
    private SecurityContext securityContext;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private CardService cardService;

    private User mockUser;

    private static final String CARD_NUMBER = "4456897999999999";
    private static final String CARD_HASH = "abc123hash";
    private static final String ENCRYPTED_CARD = "encryptedCardValue";

    @BeforeEach
    void setUp() {
        mockUser = User.builder()
                .id(1L)
                .username("testuser")
                .password("hashedpassword")
                .role("USER")
                .active(true)
                .build();
    }

    /**
     * Sets up SecurityContext — only called by tests that need the authenticated user.
     * insertCard requires createdBy — other methods don't need it.
     */
    private void mockSecurityContext() {
        SecurityContextHolder.setContext(securityContext);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(mockUser);
    }

    @Test
    @DisplayName("Should insert card successfully")
    void shouldInsertCardSuccessfully() {
        mockSecurityContext();

        CardDTO.SingleCardRequest request = CardDTO.SingleCardRequest.builder()
                .cardNumber(CARD_NUMBER)
                .build();

        Card savedCard = Card.builder()
                .id(1L)
                .cardIdentifier("SINGLE")
                .cardNumber(ENCRYPTED_CARD)
                .cardHash(CARD_HASH)
                .status(Card.CardStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .createdBy(mockUser)
                .build();

        when(encryptionService.hash(CARD_NUMBER)).thenReturn(CARD_HASH);
        when(cardRepository.existsByCardHash(CARD_HASH)).thenReturn(false);
        when(encryptionService.encrypt(CARD_NUMBER)).thenReturn(ENCRYPTED_CARD);
        when(cardRepository.save(any(Card.class))).thenReturn(savedCard);

        CardDTO.CardResponse response = cardService.insertCard(request);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getCardIdentifier()).isEqualTo("SINGLE");
        assertThat(response.getStatus()).isEqualTo("ACTIVE");

        verify(cardRepository).save(any(Card.class));
        verify(encryptionService).encrypt(CARD_NUMBER);
    }

    @Test
    @DisplayName("Should throw BusinessException when card already exists")
    void shouldThrowWhenCardAlreadyExists() {
        CardDTO.SingleCardRequest request = CardDTO.SingleCardRequest.builder()
                .cardNumber(CARD_NUMBER)
                .build();

        when(encryptionService.hash(CARD_NUMBER)).thenReturn(CARD_HASH);
        when(cardRepository.existsByCardHash(CARD_HASH)).thenReturn(true);

        assertThatThrownBy(() -> cardService.insertCard(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Card already exists");

        verify(cardRepository, never()).save(any(Card.class));
        verify(encryptionService, never()).encrypt(anyString());
    }

    @Test
    @DisplayName("Should return exists true with ACTIVE status when card is found")
    void shouldReturnExistsTrueWhenCardFound() {
        Card existingCard = Card.builder()
                .id(42L)
                .cardHash(CARD_HASH)
                .status(Card.CardStatus.ACTIVE)
                .build();

        when(encryptionService.hash(CARD_NUMBER)).thenReturn(CARD_HASH);
        when(cardRepository.findByCardHash(CARD_HASH)).thenReturn(Optional.of(existingCard));

        CardDTO.LookupResponse response = cardService.lookupCard(CARD_NUMBER);

        assertThat(response.isExists()).isTrue();
        assertThat(response.getId()).isEqualTo(42L);
        assertThat(response.getStatus()).isEqualTo("ACTIVE");
        assertThat(response.getMessage()).contains("active");
    }

    @Test
    @DisplayName("Should return BLOCKED status message when card is blocked")
    void shouldReturnBlockedMessageWhenCardIsBlocked() {
        Card blockedCard = Card.builder()
                .id(42L)
                .cardHash(CARD_HASH)
                .status(Card.CardStatus.BLOCKED)
                .build();

        when(encryptionService.hash(CARD_NUMBER)).thenReturn(CARD_HASH);
        when(cardRepository.findByCardHash(CARD_HASH)).thenReturn(Optional.of(blockedCard));

        CardDTO.LookupResponse response = cardService.lookupCard(CARD_NUMBER);

        assertThat(response.isExists()).isTrue();
        assertThat(response.getStatus()).isEqualTo("BLOCKED");
        assertThat(response.getMessage()).contains("blocked");
    }

    @Test
    @DisplayName("Should return exists false when card is not found")
    void shouldReturnExistsFalseWhenCardNotFound() {
        when(encryptionService.hash(CARD_NUMBER)).thenReturn(CARD_HASH);
        when(cardRepository.findByCardHash(CARD_HASH)).thenReturn(Optional.empty());

        CardDTO.LookupResponse response = cardService.lookupCard(CARD_NUMBER);

        assertThat(response.isExists()).isFalse();
        assertThat(response.getId()).isNull();
        assertThat(response.getStatus()).isNull();
        assertThat(response.getMessage()).contains("not found");
    }

    @Test
    @DisplayName("Should trim whitespace from card number before lookup")
    void shouldTrimCardNumberBeforeLookup() {
        String cardWithSpaces = "  " + CARD_NUMBER + "  ";

        when(encryptionService.hash(CARD_NUMBER)).thenReturn(CARD_HASH);
        when(cardRepository.findByCardHash(CARD_HASH)).thenReturn(Optional.empty());

        cardService.lookupCard(cardWithSpaces);

        verify(encryptionService).hash(CARD_NUMBER);
    }

    @Test
    @DisplayName("Should block an ACTIVE card successfully")
    void shouldBlockActiveCard() {
        Card activeCard = Card.builder()
                .id(1L)
                .cardIdentifier("SINGLE")
                .cardHash(CARD_HASH)
                .status(Card.CardStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .build();

        when(cardRepository.findById(1L)).thenReturn(Optional.of(activeCard));

        CardDTO.CardResponse response = cardService.blockCard(1L);

        assertThat(response.getStatus()).isEqualTo("BLOCKED");
        assertThat(response.getMessage()).contains("blocked successfully");

        verify(cardRepository).updateStatus(1L, Card.CardStatus.BLOCKED);
    }

    @Test
    @DisplayName("Should throw BusinessException when card is already blocked")
    void shouldThrowWhenCardAlreadyBlocked() {
        Card blockedCard = Card.builder()
                .id(1L)
                .status(Card.CardStatus.BLOCKED)
                .build();

        when(cardRepository.findById(1L)).thenReturn(Optional.of(blockedCard));

        assertThatThrownBy(() -> cardService.blockCard(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already blocked");

        verify(cardRepository, never()).updateStatus(any(), any());
    }

    @Test
    @DisplayName("Should throw BusinessException when trying to block a CANCELLED card")
    void shouldThrowWhenBlockingCancelledCard() {
        Card cancelledCard = Card.builder()
                .id(1L)
                .status(Card.CardStatus.CANCELLED)
                .build();

        when(cardRepository.findById(1L)).thenReturn(Optional.of(cancelledCard));

        assertThatThrownBy(() -> cardService.blockCard(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Cannot block a cancelled card");

        verify(cardRepository, never()).updateStatus(any(), any());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when card not found for blocking")
    void shouldThrowWhenCardNotFoundForBlocking() {
        when(cardRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.blockCard(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(cardRepository, never()).updateStatus(any(), any());
    }

    @Test
    @DisplayName("Should unblock a BLOCKED card successfully")
    void shouldUnblockBlockedCard() {
        Card blockedCard = Card.builder()
                .id(1L)
                .cardIdentifier("SINGLE")
                .cardHash(CARD_HASH)
                .status(Card.CardStatus.BLOCKED)
                .createdAt(LocalDateTime.now())
                .build();

        when(cardRepository.findById(1L)).thenReturn(Optional.of(blockedCard));

        CardDTO.CardResponse response = cardService.unblockCard(1L);

        assertThat(response.getStatus()).isEqualTo("ACTIVE");
        assertThat(response.getMessage()).contains("unblocked successfully");

        verify(cardRepository).updateStatus(1L, Card.CardStatus.ACTIVE);
    }

    @Test
    @DisplayName("Should throw BusinessException when card is already active")
    void shouldThrowWhenCardAlreadyActive() {
        Card activeCard = Card.builder()
                .id(1L)
                .status(Card.CardStatus.ACTIVE)
                .build();

        when(cardRepository.findById(1L)).thenReturn(Optional.of(activeCard));

        assertThatThrownBy(() -> cardService.unblockCard(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already active");

        verify(cardRepository, never()).updateStatus(any(), any());
    }

    @Test
    @DisplayName("Should throw BusinessException when trying to unblock a CANCELLED card")
    void shouldThrowWhenUnblockingCancelledCard() {
        Card cancelledCard = Card.builder()
                .id(1L)
                .status(Card.CardStatus.CANCELLED)
                .build();

        when(cardRepository.findById(1L)).thenReturn(Optional.of(cancelledCard));

        assertThatThrownBy(() -> cardService.unblockCard(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cancellation is permanent");

        verify(cardRepository, never()).updateStatus(any(), any());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when card not found for unblocking")
    void shouldThrowWhenCardNotFoundForUnblocking() {
        when(cardRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.unblockCard(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(cardRepository, never()).updateStatus(any(), any());
    }
}
