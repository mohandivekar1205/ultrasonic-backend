package com.ultrasonic.demo.service;

import com.ultrasonic.demo.entity.BlockedUser;
import com.ultrasonic.demo.entity.User;
import com.ultrasonic.demo.repository.BlockedUserRepository;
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

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BlockServiceTest {

    @Mock
    private BlockedUserRepository blockedUserRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private BlockService blockService;

    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        alice = new User();
        alice.setId(UUID.randomUUID());
        alice.setUsername("alice");

        bob = new User();
        bob.setId(UUID.randomUUID());
        bob.setUsername("bob");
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
    void blockUser_savesAndReturnsBlockedStatus() {
        setAuthenticatedUser(alice);
        when(userRepository.findById(bob.getId())).thenReturn(Optional.of(bob));
        when(blockedUserRepository.existsByBlockerIdAndBlockedId(alice.getId(), bob.getId()))
                .thenReturn(false)
                .thenReturn(true);
        when(blockedUserRepository.existsByBlockerIdAndBlockedId(bob.getId(), alice.getId()))
                .thenReturn(false);

        Map<String, Object> status = blockService.blockUser(bob.getId());

        verify(blockedUserRepository).save(any(BlockedUser.class));
        assertEquals(true, status.get("blockedByMe"));
        assertEquals(false, status.get("blockedMe"));
        assertEquals(true, status.get("isBlocked"));
    }

    @Test
    void unblockUser_deletesAndReturnsUnblockedStatus() {
        setAuthenticatedUser(alice);
        BlockedUser bu = new BlockedUser();
        bu.setBlockerId(alice.getId());
        bu.setBlockedId(bob.getId());

        when(blockedUserRepository.findByBlockerIdAndBlockedId(alice.getId(), bob.getId()))
                .thenReturn(Optional.of(bu));
        when(blockedUserRepository.existsByBlockerIdAndBlockedId(alice.getId(), bob.getId()))
                .thenReturn(false);
        when(blockedUserRepository.existsByBlockerIdAndBlockedId(bob.getId(), alice.getId()))
                .thenReturn(false);

        Map<String, Object> status = blockService.unblockUser(bob.getId());

        verify(blockedUserRepository).delete(bu);
        assertEquals(false, status.get("isBlocked"));
    }

    @Test
    void blockUser_rejectsSelf() {
        setAuthenticatedUser(alice);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> blockService.blockUser(alice.getId()));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }
}
