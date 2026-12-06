package com.ultrasonic.demo.service;

import com.ultrasonic.demo.entity.BlockedUser;
import com.ultrasonic.demo.entity.User;
import com.ultrasonic.demo.repository.BlockedUserRepository;
import com.ultrasonic.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class BlockService {

    @Autowired
    private BlockedUserRepository blockedUserRepository;

    @Autowired
    private UserRepository userRepository;

    private User getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    @Transactional
    public Map<String, Object> blockUser(UUID targetUserId) {
        User currentUser = getCurrentUser();
        if (targetUserId == null || currentUser.getId().equals(targetUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid target user");
        }
        if (userRepository.findById(targetUserId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }

        if (!blockedUserRepository.existsByBlockerIdAndBlockedId(currentUser.getId(), targetUserId)) {
            BlockedUser bu = new BlockedUser();
            bu.setBlockerId(currentUser.getId());
            bu.setBlockedId(targetUserId);
            blockedUserRepository.save(bu);
        }

        return buildStatusMap(currentUser.getId(), targetUserId);
    }

    @Transactional
    public Map<String, Object> unblockUser(UUID targetUserId) {
        User currentUser = getCurrentUser();
        if (targetUserId == null || currentUser.getId().equals(targetUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid target user");
        }
        blockedUserRepository.findByBlockerIdAndBlockedId(currentUser.getId(), targetUserId)
                .ifPresent(blockedUserRepository::delete);

        return buildStatusMap(currentUser.getId(), targetUserId);
    }

    public Map<String, Object> getBlockStatus(UUID targetUserId) {
        User currentUser = getCurrentUser();
        if (targetUserId == null || currentUser.getId().equals(targetUserId)) {
            Map<String, Object> empty = new HashMap<>();
            empty.put("blockedByMe", false);
            empty.put("blockedMe", false);
            empty.put("isBlocked", false);
            return empty;
        }
        return buildStatusMap(currentUser.getId(), targetUserId);
    }

    private Map<String, Object> buildStatusMap(UUID currentUserId, UUID targetUserId) {
        boolean blockedByMe = blockedUserRepository.existsByBlockerIdAndBlockedId(currentUserId, targetUserId);
        boolean blockedMe = blockedUserRepository.existsByBlockerIdAndBlockedId(targetUserId, currentUserId);
        Map<String, Object> status = new HashMap<>();
        status.put("blockedByMe", blockedByMe);
        status.put("blockedMe", blockedMe);
        status.put("isBlocked", blockedByMe || blockedMe);
        return status;
    }
}
