package com.ultrasonic.demo.dto;

import lombok.Data;
import java.util.UUID;

@Data
public class ConversationSummaryDto {
    private UUID id;
    private UUID otherUserId;
    private String otherUsername;
    private String otherDisplayName;
    private String lastMessage;
    private Long lastMessageTime;
    private String avatarLetter;
    private boolean isGroup;
    private boolean isChannel;
    private boolean isBroadcast;
    private String description;
    private UUID createdBy;
    private long subscriberCount;
    private long memberCount;
    private long unreadCount;
    private boolean unread;
}
