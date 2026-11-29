package com.ultrasonic.demo.service;

import com.ultrasonic.demo.dto.ChannelDto;
import com.ultrasonic.demo.dto.CreateMessageRequest;
import com.ultrasonic.demo.dto.MessageResponseDto;
import com.ultrasonic.demo.entity.Channel;
import com.ultrasonic.demo.entity.ChannelSubscriber;
import com.ultrasonic.demo.entity.ChannelSubscriberId;
import com.ultrasonic.demo.entity.Message;
import com.ultrasonic.demo.entity.User;
import com.ultrasonic.demo.repository.ChannelRepository;
import com.ultrasonic.demo.repository.ChannelSubscriberRepository;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChannelServiceTest {

    @Mock
    private ChannelRepository channelRepository;

    @Mock
    private ChannelSubscriberRepository channelSubscriberRepository;

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ChannelService channelService;

    private User creator;
    private User subscriber;

    @BeforeEach
    void setUp() {
        creator = new User();
        creator.setId(UUID.randomUUID());
        creator.setUsername("creator");
        creator.setDisplayName("Channel Creator");

        subscriber = new User();
        subscriber.setId(UUID.randomUUID());
        subscriber.setUsername("subscriber");
        subscriber.setDisplayName("Channel Subscriber");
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
    void createChannel_subscribesCreatorAndInitialSubscribers() {
        setAuthenticatedUser(creator);
        UUID channelId = UUID.randomUUID();
        when(channelRepository.save(any(Channel.class))).thenAnswer(inv -> {
            Channel ch = inv.getArgument(0);
            ch.setId(channelId);
            return ch;
        });
        when(channelSubscriberRepository.countByChannelId(channelId)).thenReturn(2L);

        ChannelDto dto = channelService.createChannel("Announcements", "Official updates", List.of(subscriber.getId()));

        assertEquals(channelId, dto.getId());
        assertEquals("Announcements", dto.getName());
        assertEquals("Official updates", dto.getDescription());
        assertTrue(dto.isCreator());
        assertTrue(dto.isSubscribed());
        assertEquals(2L, dto.getSubscriberCount());
        verify(channelSubscriberRepository, times(2)).save(any(ChannelSubscriber.class));
    }

    @Test
    void createMessage_byNonCreator_throwsForbidden() {
        setAuthenticatedUser(subscriber);
        UUID channelId = UUID.randomUUID();
        Channel channel = new Channel();
        channel.setId(channelId);
        channel.setName("News");
        channel.setCreatedBy(creator.getId());

        when(channelRepository.findById(channelId)).thenReturn(Optional.of(channel));

        CreateMessageRequest req = new CreateMessageRequest();
        req.setContent("Unauthorized broadcast");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> channelService.createMessage(channelId, req));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(messageRepository, never()).save(any());
    }

    @Test
    void createMessage_byCreator_savesChannelMessageOnly() {
        setAuthenticatedUser(creator);
        UUID channelId = UUID.randomUUID();
        Channel channel = new Channel();
        channel.setId(channelId);
        channel.setName("News");
        channel.setCreatedBy(creator.getId());

        when(channelRepository.findById(channelId)).thenReturn(Optional.of(channel));
        when(messageRepository.save(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateMessageRequest req = new CreateMessageRequest();
        req.setContent("Hello subscribers!");

        MessageResponseDto res = channelService.createMessage(channelId, req);

        ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
        verify(messageRepository).save(captor.capture());
        Message saved = captor.getValue();

        assertEquals(channelId, saved.getChannelId());
        assertNull(saved.getConversationId());
        assertNull(saved.getGroupId());
        assertEquals("Hello subscribers!", res.getContent());
        assertEquals(channelId, res.getChannelId());
    }

    @Test
    void subscribeAndUnsubscribe_updatesSubscriberRecord() {
        setAuthenticatedUser(subscriber);
        UUID channelId = UUID.randomUUID();
        Channel channel = new Channel();
        channel.setId(channelId);
        channel.setName("Tech");
        channel.setCreatedBy(creator.getId());

        when(channelRepository.findById(channelId)).thenReturn(Optional.of(channel));
        when(channelSubscriberRepository.existsByChannelIdAndUserId(channelId, subscriber.getId())).thenReturn(false);
        when(channelSubscriberRepository.countByChannelId(channelId)).thenReturn(2L, 1L);

        ChannelDto subDto = channelService.subscribe(channelId);
        assertTrue(subDto.isSubscribed());
        verify(channelSubscriberRepository).save(any(ChannelSubscriber.class));

        ChannelSubscriber existing = new ChannelSubscriber();
        existing.setChannelId(channelId);
        existing.setUserId(subscriber.getId());
        when(channelSubscriberRepository.findById(new ChannelSubscriberId(channelId, subscriber.getId())))
                .thenReturn(Optional.of(existing));

        ChannelDto unsubDto = channelService.unsubscribe(channelId);
        assertFalse(unsubDto.isSubscribed());
        verify(channelSubscriberRepository).delete(existing);
    }

    @Test
    void markChannelAsRead_updatesLastReadAt() {
        setAuthenticatedUser(subscriber);
        UUID channelId = UUID.randomUUID();
        ChannelSubscriber existing = new ChannelSubscriber();
        existing.setChannelId(channelId);
        existing.setUserId(subscriber.getId());
        existing.setLastReadAt(null);

        when(channelSubscriberRepository.findById(new ChannelSubscriberId(channelId, subscriber.getId())))
                .thenReturn(Optional.of(existing));

        channelService.markChannelAsRead(channelId);

        assertNotNull(existing.getLastReadAt());
        verify(channelSubscriberRepository).save(existing);
    }
}
