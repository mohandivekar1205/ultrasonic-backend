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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class ChannelService {

    @Autowired
    private ChannelRepository channelRepository;

    @Autowired
    private ChannelSubscriberRepository channelSubscriberRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private UserRepository userRepository;

    private User getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    @Transactional
    public ChannelDto createChannel(String name, String description, List<UUID> initialSubscriberIds) {
        if (name == null || name.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Channel name is required");
        }
        User currentUser = getCurrentUser();
        Channel channel = new Channel();
        channel.setName(name.trim());
        channel.setDescription(description != null ? description.trim() : null);
        channel.setCreatedBy(currentUser.getId());
        channel = channelRepository.save(channel);

        addSubscriberInternal(channel.getId(), currentUser.getId());

        if (initialSubscriberIds != null) {
            for (UUID subscriberId : initialSubscriberIds) {
                if (subscriberId != null && !subscriberId.equals(currentUser.getId())) {
                    addSubscriberInternal(channel.getId(), subscriberId);
                }
            }
        }

        return mapToDto(channel, currentUser.getId(), true);
    }

    public List<ChannelDto> searchChannels(String query) {
        User currentUser = getCurrentUser();
        List<Channel> channels = (query == null || query.trim().isEmpty())
                ? channelRepository.findAllByOrderByCreatedAtDesc()
                : channelRepository.findByNameContainingIgnoreCaseOrderByCreatedAtDesc(query.trim());

        return channels.stream()
                .map(ch -> mapToDto(
                        ch,
                        currentUser.getId(),
                        channelSubscriberRepository.existsByChannelIdAndUserId(ch.getId(), currentUser.getId())))
                .toList();
    }

    public ChannelDto getChannelDetails(UUID channelId) {
        User currentUser = getCurrentUser();
        Channel channel = channelRepository.findById(channelId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Channel not found"));
        boolean subscribed = channelSubscriberRepository.existsByChannelIdAndUserId(channelId, currentUser.getId());
        return mapToDto(channel, currentUser.getId(), subscribed);
    }

    @Transactional
    public ChannelDto subscribe(UUID channelId) {
        User currentUser = getCurrentUser();
        Channel channel = channelRepository.findById(channelId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Channel not found"));
        if (!channelSubscriberRepository.existsByChannelIdAndUserId(channelId, currentUser.getId())) {
            addSubscriberInternal(channelId, currentUser.getId());
        }
        return mapToDto(channel, currentUser.getId(), true);
    }

    @Transactional
    public ChannelDto unsubscribe(UUID channelId) {
        User currentUser = getCurrentUser();
        Channel channel = channelRepository.findById(channelId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Channel not found"));
        if (channel.getCreatedBy() != null && channel.getCreatedBy().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Channel creator cannot unsubscribe from their own channel");
        }
        channelSubscriberRepository.findById(new ChannelSubscriberId(channelId, currentUser.getId()))
                .ifPresent(channelSubscriberRepository::delete);
        return mapToDto(channel, currentUser.getId(), false);
    }

    public List<MessageResponseDto> getMessages(UUID channelId, Long beforeMs, int limit) {
        channelRepository.findById(channelId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Channel not found"));
        LocalDateTime time = beforeMs != null
                ? LocalDateTime.ofInstant(Instant.ofEpochMilli(beforeMs), ZoneId.systemDefault())
                : LocalDateTime.now().plusDays(1);
        List<Message> msgs = messageRepository.findByChannelIdAndCreatedAtBefore(channelId, time, PageRequest.of(0, limit));
        return msgs.stream().map(this::mapToMessageDto).toList();
    }

    @Transactional
    public MessageResponseDto createMessage(UUID channelId, CreateMessageRequest request) {
        User currentUser = getCurrentUser();
        Channel channel = channelRepository.findById(channelId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Channel not found"));

        if (channel.getCreatedBy() == null || !channel.getCreatedBy().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the channel creator can post broadcasts");
        }

        Message message = new Message();
        message.setId(request.getId() != null ? request.getId() : UUID.randomUUID());
        message.setChannelId(channelId);
        message.setConversationId(null);
        message.setGroupId(null);
        message.setSenderId(currentUser.getId());
        message.setContent(request.getContent());

        if (request.getType() != null) {
            message.setType(request.getType());
        }
        if (request.getTimestamp() != null) {
            message.setCreatedAt(LocalDateTime.ofInstant(Instant.ofEpochMilli(request.getTimestamp()), ZoneId.systemDefault()));
        }

        message.setMediaFileName(request.getMediaFileName());
        message.setMediaMimeType(request.getMediaMimeType());
        message.setMediaSizeBytes(request.getMediaSizeBytes());
        message.setMediaChecksum(request.getMediaChecksum());

        Message saved = messageRepository.save(message);
        saved.setSender(currentUser);
        return mapToMessageDto(saved);
    }

    @Transactional
    public void markChannelAsRead(UUID channelId) {
        User currentUser = getCurrentUser();
        channelSubscriberRepository.findById(new ChannelSubscriberId(channelId, currentUser.getId()))
                .ifPresent(sub -> {
                    sub.setLastReadAt(LocalDateTime.now());
                    channelSubscriberRepository.save(sub);
                });
    }

    private void addSubscriberInternal(UUID channelId, UUID userId) {
        ChannelSubscriber sub = new ChannelSubscriber();
        sub.setChannelId(channelId);
        sub.setUserId(userId);
        sub.setLastReadAt(LocalDateTime.now());
        channelSubscriberRepository.save(sub);
    }

    private ChannelDto mapToDto(Channel ch, UUID currentUserId, boolean subscribed) {
        long createdAtMs = ch.getCreatedAt() != null
                ? ch.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                : System.currentTimeMillis();
        String avatarLetter = (ch.getName() != null && !ch.getName().isEmpty())
                ? ch.getName().substring(0, 1).toUpperCase()
                : "C";
        return ChannelDto.builder()
                .id(ch.getId())
                .name(ch.getName())
                .description(ch.getDescription())
                .createdBy(ch.getCreatedBy())
                .subscriberCount(channelSubscriberRepository.countByChannelId(ch.getId()))
                .subscribed(subscribed)
                .creator(ch.getCreatedBy() != null && ch.getCreatedBy().equals(currentUserId))
                .avatarLetter(avatarLetter)
                .createdAt(createdAtMs)
                .build();
    }

    private MessageResponseDto mapToMessageDto(Message m) {
        String senderUsername = m.getSender() != null ? m.getSender().getUsername() : null;
        String senderDisplayName = m.getSender() != null ? m.getSender().getDisplayName() : null;
        long createdAtMs = m.getCreatedAt() != null
                ? m.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                : System.currentTimeMillis();

        return MessageResponseDto.builder()
                .id(m.getId())
                .content(m.getContent())
                .conversationId(m.getConversationId())
                .groupId(m.getGroupId())
                .channelId(m.getChannelId())
                .senderId(m.getSenderId())
                .senderUsername(senderUsername)
                .senderDisplayName(senderDisplayName)
                .type(m.getType())
                .deliveryStatus(m.getDeliveryStatus())
                .createdAt(createdAtMs)
                .mediaFileName(m.getMediaFileName())
                .mediaMimeType(m.getMediaMimeType())
                .mediaSizeBytes(m.getMediaSizeBytes())
                .mediaChecksum(m.getMediaChecksum())
                .build();
    }
}
