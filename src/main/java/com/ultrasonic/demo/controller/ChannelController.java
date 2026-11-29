package com.ultrasonic.demo.controller;

import com.ultrasonic.demo.dto.ChannelDto;
import com.ultrasonic.demo.dto.CreateMessageRequest;
import com.ultrasonic.demo.dto.MessageResponseDto;
import com.ultrasonic.demo.service.ChannelService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/channels")
public class ChannelController {

    @Autowired
    private ChannelService channelService;

    @PostMapping
    public ResponseEntity<ChannelDto> createChannel(@RequestBody CreateChannelRequest request) {
        return ResponseEntity.ok(
                channelService.createChannel(request.getName(), request.getDescription(), request.getSubscriberIds())
        );
    }

    @GetMapping
    public ResponseEntity<List<ChannelDto>> searchChannels(@RequestParam(required = false) String q) {
        return ResponseEntity.ok(channelService.searchChannels(q));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ChannelDto> getChannelDetails(@PathVariable UUID id) {
        return ResponseEntity.ok(channelService.getChannelDetails(id));
    }

    @PostMapping("/{id}/subscribe")
    public ResponseEntity<ChannelDto> subscribe(@PathVariable UUID id) {
        return ResponseEntity.ok(channelService.subscribe(id));
    }

    @DeleteMapping("/{id}/subscribe")
    public ResponseEntity<ChannelDto> unsubscribe(@PathVariable UUID id) {
        return ResponseEntity.ok(channelService.unsubscribe(id));
    }

    @GetMapping("/{id}/messages")
    public ResponseEntity<List<MessageResponseDto>> getChannelMessages(
            @PathVariable UUID id,
            @RequestParam(required = false) Long before,
            @RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(channelService.getMessages(id, before, limit));
    }

    @PostMapping("/{id}/messages")
    public ResponseEntity<MessageResponseDto> createChannelMessage(
            @PathVariable UUID id,
            @RequestBody CreateMessageRequest request) {
        return ResponseEntity.ok(channelService.createMessage(id, request));
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<Void> markChannelAsRead(@PathVariable UUID id) {
        channelService.markChannelAsRead(id);
        return ResponseEntity.ok().build();
    }
}

class CreateChannelRequest {
    private String name;
    private String description;
    private List<UUID> subscriberIds;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public List<UUID> getSubscriberIds() { return subscriberIds; }
    public void setSubscriberIds(List<UUID> subscriberIds) { this.subscriberIds = subscriberIds; }
}
