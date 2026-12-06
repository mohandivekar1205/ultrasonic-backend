package com.ultrasonic.demo.controller;

import com.ultrasonic.demo.dto.ChatRequestDto;
import com.ultrasonic.demo.service.ChatRequestService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/requests")
public class ChatRequestController {

    @Autowired
    private ChatRequestService chatRequestService;

    @PostMapping
    public ResponseEntity<ChatRequestDto> sendRequest(@RequestBody SendChatRequestBody body) {
        return ResponseEntity.ok(chatRequestService.sendRequest(body.getTargetUserId()));
    }

    @GetMapping("/incoming")
    public ResponseEntity<List<ChatRequestDto>> getIncomingRequests() {
        return ResponseEntity.ok(chatRequestService.getIncomingRequests());
    }

    @GetMapping("/sent")
    public ResponseEntity<List<ChatRequestDto>> getSentRequests() {
        return ResponseEntity.ok(chatRequestService.getSentRequests());
    }

    @GetMapping("/status/{targetUserId}")
    public ResponseEntity<Map<String, Object>> getStatusWithUser(@PathVariable UUID targetUserId) {
        return ResponseEntity.ok(chatRequestService.getStatusWithUser(targetUserId));
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<ChatRequestDto> acceptRequest(@PathVariable UUID id) {
        return ResponseEntity.ok(chatRequestService.acceptRequest(id));
    }

    @PostMapping("/{id}/decline")
    public ResponseEntity<ChatRequestDto> declineRequest(@PathVariable UUID id) {
        return ResponseEntity.ok(chatRequestService.declineRequest(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelRequest(@PathVariable UUID id) {
        chatRequestService.cancelRequest(id);
        return ResponseEntity.noContent().build();
    }
}

class SendChatRequestBody {
    private UUID targetUserId;

    public UUID getTargetUserId() { return targetUserId; }
    public void setTargetUserId(UUID targetUserId) { this.targetUserId = targetUserId; }
}
