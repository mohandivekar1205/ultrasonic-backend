package com.ultrasonic.demo.service;

import com.ultrasonic.demo.dto.ChatRequestDto;
import com.ultrasonic.demo.entity.ChatRequest;
import com.ultrasonic.demo.entity.Conversation;
import com.ultrasonic.demo.entity.User;
import com.ultrasonic.demo.repository.BlockedUserRepository;
import com.ultrasonic.demo.repository.ChatRequestRepository;
import com.ultrasonic.demo.repository.ConversationRepository;
import com.ultrasonic.demo.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatRequestServiceTest {

    @Mock
    private ChatRequestRepository chatRequestRepository;

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private BlockedUserRepository blockedUserRepository;

    @InjectMocks
    private ChatRequestService chatRequestService;

    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        alice = new User();
        alice.setId(UUID.randomUUID());
        alice.setUsername("alice");
        alice.setDisplayName("Alice");

        bob = new User();
        bob.setId(UUID.randomUUID());
        bob.setUsername("bob");
        bob.setDisplayName("Bob");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void setAuthenticatedUser(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user.getUsername(), null, List.of())
        );
        when(userRepository.findByUsername(user.getUsername())).thenReturn(Optional.of(user));
    }

    @Test
    void sendRequest_createsPendingRequest() {
        setAuthenticatedUser(alice);
        when(userRepository.findById(bob.getId())).thenReturn(Optional.of(bob));
        when(chatRequestRepository.findAllBetweenUsers(alice.getId(), bob.getId())).thenReturn(List.of());
        when(chatRequestRepository.findBySenderIdAndReceiverId(bob.getId(), alice.getId())).thenReturn(Optional.empty());
        when(chatRequestRepository.findBySenderIdAndReceiverId(alice.getId(), bob.getId())).thenReturn(Optional.empty());
        when(chatRequestRepository.save(any(ChatRequest.class))).thenAnswer(inv -> {
            ChatRequest cr = inv.getArgument(0);
            cr.setId(UUID.randomUUID());
            cr.setCreatedAt(LocalDateTime.now());
            return cr;
        });

        ChatRequestDto dto = chatRequestService.sendRequest(bob.getId());

        assertEquals("PENDING", dto.getStatus());
        assertEquals("OUTGOING", dto.getDirection());
        assertEquals(alice.getId(), dto.getSenderId());
        assertEquals(bob.getId(), dto.getReceiverId());
    }

    @Test
    void sendRequest_autoAcceptsReversePendingRequest() {
        setAuthenticatedUser(alice);
        ChatRequest reverse = new ChatRequest();
        reverse.setId(UUID.randomUUID());
        reverse.setSenderId(bob.getId());
        reverse.setReceiverId(alice.getId());
        reverse.setStatus("PENDING");
        reverse.setSender(bob);
        reverse.setReceiver(alice);

        when(userRepository.findById(bob.getId())).thenReturn(Optional.of(bob));
        when(chatRequestRepository.findAllBetweenUsers(alice.getId(), bob.getId())).thenReturn(List.of(reverse));
        when(chatRequestRepository.findBySenderIdAndReceiverId(bob.getId(), alice.getId())).thenReturn(Optional.of(reverse));
        when(chatRequestRepository.save(any(ChatRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(conversationRepository.findByUserAIdAndUserBId(any(), any())).thenReturn(Optional.empty());

        ChatRequestDto dto = chatRequestService.sendRequest(bob.getId());

        assertEquals("ACCEPTED", dto.getStatus());
        verify(conversationRepository).save(any(Conversation.class));
    }

    @Test
    void sendRequest_rejectsSelfRequest() {
        setAuthenticatedUser(alice);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> chatRequestService.sendRequest(alice.getId()));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void acceptRequest_setsAcceptedAndEnsuresConversation() {
        setAuthenticatedUser(bob);
        ChatRequest req = new ChatRequest();
        req.setId(UUID.randomUUID());
        req.setSenderId(alice.getId());
        req.setReceiverId(bob.getId());
        req.setStatus("PENDING");
        req.setSender(alice);
        req.setReceiver(bob);

        when(chatRequestRepository.findById(req.getId())).thenReturn(Optional.of(req));
        when(chatRequestRepository.save(any(ChatRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(conversationRepository.findByUserAIdAndUserBId(any(), any())).thenReturn(Optional.empty());

        ChatRequestDto dto = chatRequestService.acceptRequest(req.getId());

        assertEquals("ACCEPTED", dto.getStatus());
        verify(conversationRepository).save(any(Conversation.class));
    }

    @Test
    void acceptRequest_forbiddenForNonReceiver() {
        setAuthenticatedUser(alice);
        ChatRequest req = new ChatRequest();
        req.setId(UUID.randomUUID());
        req.setSenderId(alice.getId());
        req.setReceiverId(bob.getId());
        req.setStatus("PENDING");

        when(chatRequestRepository.findById(req.getId())).thenReturn(Optional.of(req));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> chatRequestService.acceptRequest(req.getId()));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void declineRequest_setsDeclined() {
        setAuthenticatedUser(bob);
        ChatRequest req = new ChatRequest();
        req.setId(UUID.randomUUID());
        req.setSenderId(alice.getId());
        req.setReceiverId(bob.getId());
        req.setStatus("PENDING");

        when(chatRequestRepository.findById(req.getId())).thenReturn(Optional.of(req));
        when(chatRequestRepository.save(any(ChatRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        ChatRequestDto dto = chatRequestService.declineRequest(req.getId());

        assertEquals("DECLINED", dto.getStatus());
    }

    @Test
    void cancelRequest_deletesForSender() {
        setAuthenticatedUser(alice);
        ChatRequest req = new ChatRequest();
        req.setId(UUID.randomUUID());
        req.setSenderId(alice.getId());
        req.setReceiverId(bob.getId());
        req.setStatus("PENDING");

        when(chatRequestRepository.findById(req.getId())).thenReturn(Optional.of(req));

        chatRequestService.cancelRequest(req.getId());

        verify(chatRequestRepository).delete(req);
    }

    @Test
    void getStatusWithUser_returnsPendingSent() {
        setAuthenticatedUser(alice);
        ChatRequest req = new ChatRequest();
        req.setId(UUID.randomUUID());
        req.setSenderId(alice.getId());
        req.setReceiverId(bob.getId());
        req.setStatus("PENDING");

        when(chatRequestRepository.findAllBetweenUsers(alice.getId(), bob.getId())).thenReturn(List.of(req));

        Map<String, Object> status = chatRequestService.getStatusWithUser(bob.getId());

        assertEquals("PENDING_SENT", status.get("status"));
        assertEquals(req.getId(), status.get("requestId"));
    }

    @Test
    void sendRequest_forbiddenWhenBlocked() {
        setAuthenticatedUser(alice);
        when(userRepository.findById(bob.getId())).thenReturn(Optional.of(bob));
        when(blockedUserRepository.existsBlockBetween(alice.getId(), bob.getId())).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> chatRequestService.sendRequest(bob.getId()));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }
}
