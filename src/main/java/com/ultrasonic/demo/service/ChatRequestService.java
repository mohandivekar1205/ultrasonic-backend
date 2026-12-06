package com.ultrasonic.demo.service;

import com.ultrasonic.demo.dto.ChatRequestDto;
import com.ultrasonic.demo.entity.ChatRequest;
import com.ultrasonic.demo.entity.Conversation;
import com.ultrasonic.demo.entity.User;
import com.ultrasonic.demo.repository.BlockedUserRepository;
import com.ultrasonic.demo.repository.ChatRequestRepository;
import com.ultrasonic.demo.repository.ConversationRepository;
import com.ultrasonic.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class ChatRequestService {

    @Autowired
    private ChatRequestRepository chatRequestRepository;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BlockedUserRepository blockedUserRepository;

    private User getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    @Transactional
    public ChatRequestDto sendRequest(UUID targetUserId) {
        User currentUser = getCurrentUser();
        if (targetUserId == null || currentUser.getId().equals(targetUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid target user");
        }
        User targetUser = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (blockedUserRepository.existsBlockBetween(currentUser.getId(), targetUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot send chat request: user is blocked");
        }

        // If already accepted in either direction, return it
        List<ChatRequest> between = chatRequestRepository.findAllBetweenUsers(currentUser.getId(), targetUserId);
        for (ChatRequest cr : between) {
            if ("ACCEPTED".equals(cr.getStatus())) {
                return mapToDto(cr, currentUser.getId());
            }
        }

        // If targetUser already sent a PENDING request to currentUser, auto-accept it
        Optional<ChatRequest> reversePending = chatRequestRepository.findBySenderIdAndReceiverId(targetUserId, currentUser.getId());
        if (reversePending.isPresent() && "PENDING".equals(reversePending.get().getStatus())) {
            ChatRequest req = reversePending.get();
            req.setStatus("ACCEPTED");
            req.setUpdatedAt(LocalDateTime.now());
            ChatRequest saved = chatRequestRepository.save(req);
            ensureConversationExists(currentUser.getId(), targetUserId);
            return mapToDto(saved, currentUser.getId());
        }

        // Create or re-open request from currentUser -> targetUser
        ChatRequest req = chatRequestRepository.findBySenderIdAndReceiverId(currentUser.getId(), targetUserId)
                .orElseGet(() -> {
                    ChatRequest cr = new ChatRequest();
                    cr.setSenderId(currentUser.getId());
                    cr.setReceiverId(targetUserId);
                    return cr;
                });
        req.setStatus("PENDING");
        req.setUpdatedAt(LocalDateTime.now());
        ChatRequest saved = chatRequestRepository.save(req);
        saved.setSender(currentUser);
        saved.setReceiver(targetUser);
        return mapToDto(saved, currentUser.getId());
    }

    public List<ChatRequestDto> getIncomingRequests() {
        User currentUser = getCurrentUser();
        return chatRequestRepository.findByReceiverIdAndStatusWithUsers(currentUser.getId(), "PENDING")
                .stream()
                .map(cr -> mapToDto(cr, currentUser.getId()))
                .toList();
    }

    public List<ChatRequestDto> getSentRequests() {
        User currentUser = getCurrentUser();
        return chatRequestRepository.findBySenderIdAndStatusWithUsers(currentUser.getId(), "PENDING")
                .stream()
                .map(cr -> mapToDto(cr, currentUser.getId()))
                .toList();
    }

    public Map<String, Object> getStatusWithUser(UUID targetUserId) {
        User currentUser = getCurrentUser();
        Map<String, Object> result = new HashMap<>();
        if (targetUserId == null) {
            result.put("status", "NONE");
            return result;
        }
        List<ChatRequest> between = chatRequestRepository.findAllBetweenUsers(currentUser.getId(), targetUserId);
        for (ChatRequest cr : between) {
            if ("ACCEPTED".equals(cr.getStatus())) {
                result.put("status", "ACCEPTED");
                result.put("requestId", cr.getId());
                return result;
            }
        }
        for (ChatRequest cr : between) {
            if ("PENDING".equals(cr.getStatus())) {
                result.put("status", cr.getSenderId().equals(currentUser.getId()) ? "PENDING_SENT" : "PENDING_RECEIVED");
                result.put("requestId", cr.getId());
                return result;
            }
        }
        for (ChatRequest cr : between) {
            if ("DECLINED".equals(cr.getStatus())) {
                result.put("status", "DECLINED");
                result.put("requestId", cr.getId());
                return result;
            }
        }
        result.put("status", "NONE");
        return result;
    }

    @Transactional
    public ChatRequestDto acceptRequest(UUID requestId) {
        User currentUser = getCurrentUser();
        ChatRequest cr = chatRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found"));
        if (!cr.getReceiverId().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the recipient can accept this request");
        }
        cr.setStatus("ACCEPTED");
        cr.setUpdatedAt(LocalDateTime.now());
        ChatRequest saved = chatRequestRepository.save(cr);
        ensureConversationExists(cr.getSenderId(), cr.getReceiverId());
        return mapToDto(saved, currentUser.getId());
    }

    @Transactional
    public ChatRequestDto declineRequest(UUID requestId) {
        User currentUser = getCurrentUser();
        ChatRequest cr = chatRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found"));
        if (!cr.getReceiverId().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the recipient can decline this request");
        }
        cr.setStatus("DECLINED");
        cr.setUpdatedAt(LocalDateTime.now());
        ChatRequest saved = chatRequestRepository.save(cr);
        return mapToDto(saved, currentUser.getId());
    }

    @Transactional
    public void cancelRequest(UUID requestId) {
        User currentUser = getCurrentUser();
        ChatRequest cr = chatRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found"));
        if (!cr.getSenderId().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the sender can cancel this request");
        }
        chatRequestRepository.delete(cr);
    }

    private void ensureConversationExists(UUID u1, UUID u2) {
        UUID userAId = u1.toString().compareTo(u2.toString()) < 0 ? u1 : u2;
        UUID userBId = u1.toString().compareTo(u2.toString()) < 0 ? u2 : u1;
        if (conversationRepository.findByUserAIdAndUserBId(userAId, userBId).isEmpty()) {
            Conversation conv = new Conversation();
            conv.setUserAId(userAId);
            conv.setUserBId(userBId);
            conversationRepository.save(conv);
        }
    }

    private ChatRequestDto mapToDto(ChatRequest cr, UUID currentUserId) {
        long createdAtMs = cr.getCreatedAt() != null
                ? cr.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                : System.currentTimeMillis();
        return ChatRequestDto.builder()
                .id(cr.getId())
                .senderId(cr.getSenderId())
                .senderUsername(cr.getSender() != null ? cr.getSender().getUsername() : null)
                .senderDisplayName(cr.getSender() != null ? cr.getSender().getDisplayName() : null)
                .receiverId(cr.getReceiverId())
                .receiverUsername(cr.getReceiver() != null ? cr.getReceiver().getUsername() : null)
                .receiverDisplayName(cr.getReceiver() != null ? cr.getReceiver().getDisplayName() : null)
                .status(cr.getStatus())
                .direction(cr.getSenderId().equals(currentUserId) ? "OUTGOING" : "INCOMING")
                .createdAt(createdAtMs)
                .build();
    }
}
