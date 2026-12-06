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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class BroadcastService {

    @Autowired
    private BroadcastRepository broadcastRepository;

    @Autowired
    private BroadcastMemberRepository broadcastMemberRepository;

    @Autowired
    private ConversationRepository conversationRepository;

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
    public BroadcastDto createBroadcast(String name, String description, List<UUID> memberIds) {
        if (name == null || name.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Broadcast name is required");
        }
        User currentUser = getCurrentUser();

        Broadcast broadcast = new Broadcast();
        broadcast.setName(name.trim());
        broadcast.setDescription(description != null ? description.trim() : null);
        broadcast.setCreatedBy(currentUser.getId());
        broadcast = broadcastRepository.save(broadcast);

        if (memberIds != null) {
            for (UUID memberId : memberIds) {
                if (memberId != null && !memberId.equals(currentUser.getId())) {
                    BroadcastMember bm = new BroadcastMember();
                    bm.setBroadcastId(broadcast.getId());
                    bm.setUserId(memberId);
                    broadcastMemberRepository.save(bm);
                }
            }
        }

        return mapToDto(broadcast);
    }

    public BroadcastDto getBroadcastDetails(UUID broadcastId) {
        User currentUser = getCurrentUser();
        Broadcast broadcast = broadcastRepository.findById(broadcastId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Broadcast not found"));
        if (broadcast.getCreatedBy() == null || !broadcast.getCreatedBy().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to view this broadcast");
        }
        return mapToDto(broadcast);
    }

    @Transactional
    public BroadcastDto updateBroadcast(UUID broadcastId, String name, String description, List<UUID> memberIds) {
        User currentUser = getCurrentUser();
        Broadcast broadcast = broadcastRepository.findById(broadcastId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Broadcast not found"));
        if (broadcast.getCreatedBy() == null || !broadcast.getCreatedBy().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the broadcast creator can edit this broadcast");
        }

        if (name != null && !name.trim().isEmpty()) {
            broadcast.setName(name.trim());
        }
        if (description != null) {
            broadcast.setDescription(description.trim());
        }
        broadcast = broadcastRepository.save(broadcast);

        if (memberIds != null) {
            Set<UUID> desired = new HashSet<>(memberIds);
            desired.remove(currentUser.getId());

            List<BroadcastMember> currentMembers = broadcastMemberRepository.findByBroadcastId(broadcastId);
            Set<UUID> currentIds = new HashSet<>();
            for (BroadcastMember bm : currentMembers) {
                currentIds.add(bm.getUserId());
                if (!desired.contains(bm.getUserId())) {
                    broadcastMemberRepository.delete(bm);
                }
            }

            for (UUID uid : desired) {
                if (uid != null && !currentIds.contains(uid)) {
                    BroadcastMember bm = new BroadcastMember();
                    bm.setBroadcastId(broadcastId);
                    bm.setUserId(uid);
                    broadcastMemberRepository.save(bm);
                }
            }
        }

        return mapToDto(broadcast);
    }

    public List<GroupMemberResponseDto> getMembers(UUID broadcastId) {
        User currentUser = getCurrentUser();
        Broadcast broadcast = broadcastRepository.findById(broadcastId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Broadcast not found"));
        if (broadcast.getCreatedBy() == null || !broadcast.getCreatedBy().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to view this broadcast");
        }

        List<BroadcastMember> members = broadcastMemberRepository.findByBroadcastIdWithUser(broadcastId);
        return members.stream().map(bm -> {
            User u = bm.getUser();
            String username = u != null ? u.getUsername() : "Unknown";
            String displayName = u != null ? u.getDisplayName() : null;
            String nameToUse = (displayName != null && !displayName.isEmpty()) ? displayName : username;
            String avatarLetter = nameToUse.substring(0, 1).toUpperCase();
            long addedAtMs = bm.getAddedAt() != null
                    ? bm.getAddedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    : System.currentTimeMillis();

            return GroupMemberResponseDto.builder()
                    .userId(bm.getUserId())
                    .username(username)
                    .displayName(displayName)
                    .avatarLetter(avatarLetter)
                    .joinedAt(addedAtMs)
                    .build();
        }).toList();
    }

    public List<MessageResponseDto> getMessages(UUID broadcastId, Long beforeMs, int limit) {
        User currentUser = getCurrentUser();
        Broadcast broadcast = broadcastRepository.findById(broadcastId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Broadcast not found"));
        if (broadcast.getCreatedBy() == null || !broadcast.getCreatedBy().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to view this broadcast");
        }

        LocalDateTime time = beforeMs != null
                ? LocalDateTime.ofInstant(Instant.ofEpochMilli(beforeMs), ZoneId.systemDefault())
                : LocalDateTime.now().plusDays(1);
        List<Message> msgs = messageRepository.findByBroadcastIdAndCreatedAtBefore(broadcastId, time, PageRequest.of(0, limit));
        return msgs.stream().map(this::mapToMessageDto).toList();
    }

    @Transactional
    public MessageResponseDto createMessage(UUID broadcastId, CreateMessageRequest request) {
        User sender = getCurrentUser();
        Broadcast broadcast = broadcastRepository.findById(broadcastId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Broadcast not found"));

        if (broadcast.getCreatedBy() == null || !broadcast.getCreatedBy().equals(sender.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the broadcast creator can send messages");
        }

        LocalDateTime createdAt = request.getTimestamp() != null
                ? LocalDateTime.ofInstant(Instant.ofEpochMilli(request.getTimestamp()), ZoneId.systemDefault())
                : LocalDateTime.now();

        // 1. Save sender's broadcast thread copy
        Message broadcastMsg = buildBaseMessage(request, sender, createdAt);
        broadcastMsg.setId(request.getId() != null ? request.getId() : UUID.randomUUID());
        broadcastMsg.setBroadcastId(broadcastId);
        broadcastMsg.setConversationId(null);
        broadcastMsg.setGroupId(null);
        broadcastMsg.setChannelId(null);
        Message saved = messageRepository.save(broadcastMsg);
        saved.setSender(sender);

        // 2. Fan out a 1:1 direct message copy to every added broadcast member
        List<BroadcastMember> members = broadcastMemberRepository.findByBroadcastId(broadcastId);
        for (BroadcastMember bm : members) {
            UUID recipientId = bm.getUserId();
            if (recipientId == null || recipientId.equals(sender.getId())) continue;

            Conversation conv = getOrCreateDirectConversation(sender.getId(), recipientId);
            Message directCopy = buildBaseMessage(request, sender, createdAt);
            directCopy.setId(UUID.randomUUID());
            directCopy.setConversationId(conv.getId());
            directCopy.setGroupId(null);
            directCopy.setChannelId(null);
            directCopy.setBroadcastId(null);
            messageRepository.save(directCopy);
        }

        return mapToMessageDto(saved);
    }

    private Conversation getOrCreateDirectConversation(UUID userId1, UUID userId2) {
        UUID userAId = userId1.toString().compareTo(userId2.toString()) < 0 ? userId1 : userId2;
        UUID userBId = userId1.toString().compareTo(userId2.toString()) < 0 ? userId2 : userId1;

        return conversationRepository.findByUserAIdAndUserBId(userAId, userBId)
                .orElseGet(() -> {
                    Conversation c = new Conversation();
                    c.setUserAId(userAId);
                    c.setUserBId(userBId);
                    return conversationRepository.save(c);
                });
    }

    private Message buildBaseMessage(CreateMessageRequest request, User sender, LocalDateTime createdAt) {
        Message msg = new Message();
        msg.setSenderId(sender.getId());
        msg.setContent(request.getContent());
        if (request.getType() != null) {
            msg.setType(request.getType());
        }
        msg.setCreatedAt(createdAt);
        msg.setMediaFileName(request.getMediaFileName());
        msg.setMediaMimeType(request.getMediaMimeType());
        msg.setMediaSizeBytes(request.getMediaSizeBytes());
        msg.setMediaChecksum(request.getMediaChecksum());
        return msg;
    }

    private BroadcastDto mapToDto(Broadcast b) {
        long createdAtMs = b.getCreatedAt() != null
                ? b.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                : System.currentTimeMillis();
        String avatarLetter = (b.getName() != null && !b.getName().isEmpty())
                ? b.getName().substring(0, 1).toUpperCase()
                : "B";
        return BroadcastDto.builder()
                .id(b.getId())
                .name(b.getName())
                .description(b.getDescription())
                .createdBy(b.getCreatedBy())
                .memberCount(broadcastMemberRepository.countByBroadcastId(b.getId()))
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
                .broadcastId(m.getBroadcastId())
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
