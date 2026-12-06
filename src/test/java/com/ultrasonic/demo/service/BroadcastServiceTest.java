package com.ultrasonic.demo.service;

import com.ultrasonic.demo.dto.BroadcastDto;
import com.ultrasonic.demo.dto.CreateMessageRequest;
import com.ultrasonic.demo.dto.GroupMemberResponseDto;
import com.ultrasonic.demo.dto.MessageResponseDto;
import com.ultrasonic.demo.entity.Broadcast;
import com.ultrasonic.demo.entity.BroadcastMember;
import com.ultrasonic.demo.entity.Conversation;
import com.ultrasonic.demo.entity.Message;
import com.ultrasonic.demo.entity.User;
import com.ultrasonic.demo.repository.BroadcastMemberRepository;
import com.ultrasonic.demo.repository.BroadcastRepository;
import com.ultrasonic.demo.repository.ConversationRepository;
import com.ultrasonic.demo.repository.MessageRepository;
import com.ultrasonic.demo.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BroadcastServiceTest {

    @Mock
    private BroadcastRepository broadcastRepository;

    @Mock
    private BroadcastMemberRepository broadcastMemberRepository;

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private BroadcastService broadcastService;

    private User sender;
    private User member1;
    private User member2;

    @BeforeEach
    void setUp() {
        sender = new User();
        sender.setId(UUID.randomUUID());
        sender.setUsername("sender");
        sender.setDisplayName("Sender");

        member1 = new User();
        member1.setId(UUID.randomUUID());
        member1.setUsername("alice");
        member1.setDisplayName("Alice");

        member2 = new User();
        member2.setId(UUID.randomUUID());
        member2.setUsername("bob");
        member2.setDisplayName("Bob");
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
    void createBroadcast_addsMembersExcludingCreator() {
        setAuthenticatedUser(sender);
        UUID broadcastId = UUID.randomUUID();
        when(broadcastRepository.save(any(Broadcast.class))).thenAnswer(inv -> {
            Broadcast b = inv.getArgument(0);
            b.setId(broadcastId);
            return b;
        });
        when(broadcastMemberRepository.countByBroadcastId(broadcastId)).thenReturn(2L);

        BroadcastDto dto = broadcastService.createBroadcast(
                "Project Team",
                "Weekly updates",
                List.of(sender.getId(), member1.getId(), member2.getId())
        );

        assertEquals(broadcastId, dto.getId());
        assertEquals("Project Team", dto.getName());
        assertEquals("Weekly updates", dto.getDescription());
        assertEquals(2L, dto.getMemberCount());
        verify(broadcastMemberRepository, times(2)).save(any(BroadcastMember.class));
    }

    @Test
    void updateBroadcast_byCreator_updatesDescriptionAndSyncsMembers() {
        setAuthenticatedUser(sender);
        UUID broadcastId = UUID.randomUUID();
        Broadcast broadcast = new Broadcast();
        broadcast.setId(broadcastId);
        broadcast.setName("Old Team");
        broadcast.setCreatedBy(sender.getId());

        BroadcastMember bm1 = new BroadcastMember();
        bm1.setBroadcastId(broadcastId);
        bm1.setUserId(member1.getId());

        when(broadcastRepository.findById(broadcastId)).thenReturn(Optional.of(broadcast));
        when(broadcastRepository.save(any(Broadcast.class))).thenAnswer(inv -> inv.getArgument(0));
        when(broadcastMemberRepository.findByBroadcastId(broadcastId)).thenReturn(List.of(bm1));
        when(broadcastMemberRepository.countByBroadcastId(broadcastId)).thenReturn(1L);

        BroadcastDto updated = broadcastService.updateBroadcast(
                broadcastId,
                "Updated Team",
                "Updated context",
                List.of(member2.getId())
        );

        assertEquals("Updated Team", updated.getName());
        assertEquals("Updated context", updated.getDescription());
        verify(broadcastMemberRepository).delete(bm1);
        verify(broadcastMemberRepository).save(argThat(bm -> bm.getUserId().equals(member2.getId())));
    }

    @Test
    void getMembers_returnsAddedMembers() {
        setAuthenticatedUser(sender);
        UUID broadcastId = UUID.randomUUID();
        Broadcast broadcast = new Broadcast();
        broadcast.setId(broadcastId);
        broadcast.setName("Project Team");
        broadcast.setCreatedBy(sender.getId());

        BroadcastMember bm1 = new BroadcastMember();
        bm1.setBroadcastId(broadcastId);
        bm1.setUserId(member1.getId());
        bm1.setUser(member1);

        when(broadcastRepository.findById(broadcastId)).thenReturn(Optional.of(broadcast));
        when(broadcastMemberRepository.findByBroadcastIdWithUser(broadcastId)).thenReturn(List.of(bm1));

        List<GroupMemberResponseDto> members = broadcastService.getMembers(broadcastId);

        assertEquals(1, members.size());
        assertEquals("alice", members.get(0).getUsername());
    }

    @Test
    void createMessage_savesBroadcastCopyAndFansOutToDirectConversations() {
        setAuthenticatedUser(sender);
        UUID broadcastId = UUID.randomUUID();
        Broadcast broadcast = new Broadcast();
        broadcast.setId(broadcastId);
        broadcast.setName("Team");
        broadcast.setCreatedBy(sender.getId());

        BroadcastMember bm1 = new BroadcastMember();
        bm1.setBroadcastId(broadcastId);
        bm1.setUserId(member1.getId());

        BroadcastMember bm2 = new BroadcastMember();
        bm2.setBroadcastId(broadcastId);
        bm2.setUserId(member2.getId());

        Conversation conv1 = new Conversation();
        conv1.setId(UUID.randomUUID());
        Conversation conv2 = new Conversation();
        conv2.setId(UUID.randomUUID());

        when(broadcastRepository.findById(broadcastId)).thenReturn(Optional.of(broadcast));
        when(broadcastMemberRepository.findByBroadcastId(broadcastId)).thenReturn(List.of(bm1, bm2));
        when(conversationRepository.findByUserAIdAndUserBId(any(), any()))
                .thenReturn(Optional.of(conv1), Optional.of(conv2));
        when(messageRepository.save(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateMessageRequest req = new CreateMessageRequest();
        req.setContent("Meeting at 5 PM");

        MessageResponseDto res = broadcastService.createMessage(broadcastId, req);

        ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
        verify(messageRepository, times(3)).save(captor.capture());

        List<Message> savedMessages = captor.getAllValues();
        assertEquals(broadcastId, savedMessages.get(0).getBroadcastId());
        assertNull(savedMessages.get(0).getConversationId());
        assertEquals(conv1.getId(), savedMessages.get(1).getConversationId());
        assertNull(savedMessages.get(1).getBroadcastId());
        assertEquals(conv2.getId(), savedMessages.get(2).getConversationId());
        assertEquals("Meeting at 5 PM", res.getContent());
    }
}
