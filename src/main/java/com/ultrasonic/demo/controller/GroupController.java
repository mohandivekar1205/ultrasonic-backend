package com.ultrasonic.demo.controller;

import com.ultrasonic.demo.dto.CreateMessageRequest;
import com.ultrasonic.demo.dto.GroupMemberResponseDto;
import com.ultrasonic.demo.dto.MessageResponseDto;
import com.ultrasonic.demo.entity.Group;
import com.ultrasonic.demo.entity.GroupMember;
import com.ultrasonic.demo.service.GroupService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/groups")
public class GroupController {

    @Autowired
    private GroupService groupService;

    @PostMapping
    public ResponseEntity<Group> createGroup(@RequestBody CreateGroupRequest request) {
        return ResponseEntity.ok(groupService.createGroup(request.getName(), request.getDescription(), request.getMemberIds()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getGroupDetails(@PathVariable UUID id) {
        return ResponseEntity.ok(groupService.getGroupDetails(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateGroup(
            @PathVariable UUID id,
            @RequestBody CreateGroupRequest request) {
        return ResponseEntity.ok(groupService.updateGroup(id, request.getName(), request.getDescription(), request.getMemberIds()));
    }

    @PostMapping("/{id}/members")
    public ResponseEntity<GroupMember> addMember(@PathVariable UUID id, @RequestBody AddMemberRequest request) {
        return ResponseEntity.ok(groupService.addMember(id, request.getUserId()));
    }

    @GetMapping("/{id}/members")
    public ResponseEntity<List<GroupMemberResponseDto>> getMembers(@PathVariable UUID id) {
        return ResponseEntity.ok(groupService.getMembers(id));
    }

    @GetMapping("/{id}/messages")
    public ResponseEntity<List<MessageResponseDto>> getGroupMessages(
            @PathVariable UUID id,
            @RequestParam(required = false) Long before,
            @RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(groupService.getMessages(id, before, limit));
    }

    @PostMapping("/{id}/messages")
    public ResponseEntity<MessageResponseDto> createGroupMessage(
            @PathVariable UUID id,
            @RequestBody CreateMessageRequest request) {
        return ResponseEntity.ok(groupService.createMessage(id, request));
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<Void> markGroupAsRead(@PathVariable UUID id) {
        groupService.markGroupAsRead(id);
        return ResponseEntity.ok().build();
    }
}

class CreateGroupRequest {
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

class AddMemberRequest {
    private UUID userId;
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
}
