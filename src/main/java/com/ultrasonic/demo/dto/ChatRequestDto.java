package com.ultrasonic.demo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatRequestDto {
    private UUID id;
    private UUID senderId;
    private String senderUsername;
    private String senderDisplayName;
    private UUID receiverId;
    private String receiverUsername;
    private String receiverDisplayName;
    private String status;
    private String direction;
    private long createdAt;
}
