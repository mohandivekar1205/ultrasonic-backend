package com.ultrasonic.demo.controller;

import com.ultrasonic.demo.dto.BroadcastDto;
import com.ultrasonic.demo.dto.CreateMessageRequest;
import com.ultrasonic.demo.dto.GroupMemberResponseDto;
import com.ultrasonic.demo.dto.MessageResponseDto;
import com.ultrasonic.demo.service.BroadcastService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/broadcasts")
public class BroadcastController {

    @Autowired
    private BroadcastService broadcastService;

    @PostMapping
    public ResponseEntity<BroadcastDto> createBroadcast(@RequestBody CreateBroadcastRequest request) {
        return ResponseEntity.ok(broadcastService.createBroadcast(request.getName(), request.getDescription(), request.getMemberIds()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BroadcastDto> getBroadcastDetails(@PathVariable UUID id) {
        return ResponseEntity.ok(broadcastService.getBroadcastDetails(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<BroadcastDto> updateBroadcast(
            @PathVariable UUID id,
            @RequestBody CreateBroadcastRequest request) {
        return ResponseEntity.ok(broadcastService.updateBroadcast(id, request.getName(), request.getDescription(), request.getMemberIds()));
    }

    @GetMapping("/{id}/members")
    public ResponseEntity<List<GroupMemberResponseDto>> getMembers(@PathVariable UUID id) {
        return ResponseEntity.ok(broadcastService.getMembers(id));
    }

    @GetMapping("/{id}/messages")
    public ResponseEntity<List<MessageResponseDto>> getBroadcastMessages(
            @PathVariable UUID id,
            @RequestParam(required = false) Long before,
            @RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(broadcastService.getMessages(id, before, limit));
    }

    @PostMapping("/{id}/messages")
    public ResponseEntity<MessageResponseDto> createBroadcastMessage(
            @PathVariable UUID id,
            @RequestBody CreateMessageRequest request) {
        return ResponseEntity.ok(broadcastService.createMessage(id, request));
    }
}

class CreateBroadcastRequest {
    private String name;
    private String description;
    private List<UUID> memberIds;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public List<UUID> getMemberIds() { return memberIds; }
    public void setMemberIds(List<UUID> memberIds) { this.memberIds = memberIds; }
}
