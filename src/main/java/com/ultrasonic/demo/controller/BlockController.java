package com.ultrasonic.demo.controller;

import com.ultrasonic.demo.service.BlockService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/blocks")
public class BlockController {

    @Autowired
    private BlockService blockService;

    @PostMapping("/{targetUserId}")
    public ResponseEntity<Map<String, Object>> blockUser(@PathVariable UUID targetUserId) {
        return ResponseEntity.ok(blockService.blockUser(targetUserId));
    }

    @DeleteMapping("/{targetUserId}")
    public ResponseEntity<Map<String, Object>> unblockUser(@PathVariable UUID targetUserId) {
        return ResponseEntity.ok(blockService.unblockUser(targetUserId));
    }

    @GetMapping("/status/{targetUserId}")
    public ResponseEntity<Map<String, Object>> getBlockStatus(@PathVariable UUID targetUserId) {
        return ResponseEntity.ok(blockService.getBlockStatus(targetUserId));
    }
}
