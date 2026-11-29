package com.ultrasonic.demo.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
public class SignalingWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper = new ObjectMapper();

    // In-memory mapping of roomId -> Set of WebSocketSessions
    private static final Map<String, Set<WebSocketSession>> ROOMS = new ConcurrentHashMap<>();

    // Reverse mapping to easily remove session on disconnect
    private static final Map<String, String> SESSION_ROOM_MAP = new ConcurrentHashMap<>();

    // Global user-level sessions for incoming call alerts across screens
    private static final Map<String, Set<WebSocketSession>> USER_SESSIONS = new ConcurrentHashMap<>();
    private static final Map<String, String> SESSION_USER_MAP = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        // connection opened
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        SignalingMessage msg = objectMapper.readValue(message.getPayload(), SignalingMessage.class);

        if ("USER_REGISTER".equals(msg.getType())) {
            String userId = msg.getUserId();
            if (userId != null && !userId.isEmpty()) {
                Set<WebSocketSession> userSet = USER_SESSIONS.computeIfAbsent(userId, k -> new CopyOnWriteArraySet<>());
                userSet.removeIf(s -> !s.isOpen());
                userSet.add(session);
                SESSION_USER_MAP.put(session.getId(), userId);
            }
            return;
        }

        if ("CALL_INVITE".equals(msg.getType()) || "CALL_CANCEL".equals(msg.getType())) {
            msg.setSenderId(session.getId());
            String outPayload = objectMapper.writeValueAsString(msg);

            Set<String> targets = new HashSet<>();
            if (msg.getTargetUserId() != null && !msg.getTargetUserId().isEmpty()) {
                targets.add(msg.getTargetUserId());
            }
            if (msg.getTargetUserIds() != null) {
                for (String tid : msg.getTargetUserIds()) {
                    if (tid != null && !tid.isEmpty()) {
                        targets.add(tid);
                    }
                }
            }

            for (String targetUserId : targets) {
                if (targetUserId.equals(msg.getUserId())) continue;
                Set<WebSocketSession> targetSessions = USER_SESSIONS.get(targetUserId);
                if (targetSessions != null) {
                    for (WebSocketSession targetSession : targetSessions) {
                        if (targetSession.isOpen() && !targetSession.getId().equals(session.getId())) {
                            targetSession.sendMessage(new TextMessage(outPayload));
                        }
                    }
                }
            }
            return;
        }

        if (("CALL_ACCEPT".equals(msg.getType()) || "CALL_REJECT".equals(msg.getType()))
                && msg.getTargetUserId() != null && !msg.getTargetUserId().isEmpty()) {
            msg.setSenderId(session.getId());
            String outPayload = objectMapper.writeValueAsString(msg);
            Set<WebSocketSession> targetSessions = USER_SESSIONS.get(msg.getTargetUserId());
            if (targetSessions != null) {
                for (WebSocketSession targetSession : targetSessions) {
                    if (targetSession.isOpen() && !targetSession.getId().equals(session.getId())) {
                        targetSession.sendMessage(new TextMessage(outPayload));
                    }
                }
            }
            return;
        }

        String roomId = msg.getRoomId() != null ? msg.getRoomId() : null;
        if (roomId == null) return;

        if ("JOIN".equals(msg.getType())) {
            Set<WebSocketSession> roomSessions = ROOMS.computeIfAbsent(roomId, k -> new CopyOnWriteArraySet<>());
            roomSessions.removeIf(p -> !p.isOpen());

            java.util.List<String> existingPeers = new java.util.ArrayList<>();
            for (WebSocketSession peer : roomSessions) {
                if (peer.isOpen() && !peer.getId().equals(session.getId())) {
                    existingPeers.add(peer.getId());
                    String joinMsg = "{\"type\":\"PEER_JOINED\",\"roomId\":\"" + roomId + "\",\"senderId\":\"" + session.getId() + "\"}";
                    peer.sendMessage(new TextMessage(joinMsg));
                }
            }

            roomSessions.add(session);
            SESSION_ROOM_MAP.put(session.getId(), roomId);

            String peersMsg = "{\"type\":\"ROOM_PEERS\",\"roomId\":\"" + roomId + "\",\"peers\": " + objectMapper.writeValueAsString(existingPeers) + "}";
            session.sendMessage(new TextMessage(peersMsg));

        } else if ("LEAVE".equals(msg.getType())) {
            Set<WebSocketSession> roomSessions = ROOMS.get(roomId);
            if (roomSessions != null) {
                roomSessions.remove(session);
                for (WebSocketSession peer : roomSessions) {
                    if (peer.isOpen()) {
                        String leaveMsg = "{\"type\":\"PEER_LEFT\",\"roomId\":\"" + roomId + "\",\"senderId\":\"" + session.getId() + "\"}";
                        peer.sendMessage(new TextMessage(leaveMsg));
                    }
                }
            }
            SESSION_ROOM_MAP.remove(session.getId());
        } else {
            msg.setSenderId(session.getId());
            String outPayload = objectMapper.writeValueAsString(msg);

            Set<WebSocketSession> roomSessions = ROOMS.get(roomId);
            if (roomSessions != null) {
                if (msg.getTargetId() != null && !"CHAT_MESSAGE".equals(msg.getType()) && !"FILE_CHUNK".equals(msg.getType()) && !"REQUEST_FILE".equals(msg.getType())) {
                    for (WebSocketSession peer : roomSessions) {
                        if (peer.isOpen() && peer.getId().equals(msg.getTargetId())) {
                            peer.sendMessage(new TextMessage(outPayload));
                            break;
                        }
                    }
                } else {
                    for (WebSocketSession peer : roomSessions) {
                        if (peer.isOpen() && !peer.getId().equals(session.getId())) {
                            peer.sendMessage(new TextMessage(outPayload));
                        }
                    }
                }
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        String roomId = SESSION_ROOM_MAP.remove(session.getId());
        if (roomId != null) {
            Set<WebSocketSession> roomSessions = ROOMS.get(roomId);
            if (roomSessions != null) {
                roomSessions.remove(session);
                for (WebSocketSession peer : roomSessions) {
                    if (peer.isOpen()) {
                        String leaveMsg = "{\"type\":\"PEER_LEFT\",\"roomId\":\"" + roomId + "\",\"senderId\":\"" + session.getId() + "\"}";
                        peer.sendMessage(new TextMessage(leaveMsg));
                    }
                }
            }
        }

        String userId = SESSION_USER_MAP.remove(session.getId());
        if (userId != null) {
            Set<WebSocketSession> userSessions = USER_SESSIONS.get(userId);
            if (userSessions != null) {
                userSessions.remove(session);
            }
        }
    }
}
