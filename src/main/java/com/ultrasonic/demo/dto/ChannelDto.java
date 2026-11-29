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
public class ChannelDto {
    private UUID id;
    private String name;
    private String description;
    private UUID createdBy;
    private long subscriberCount;
    private boolean subscribed;
    private boolean creator;
    private String avatarLetter;
    private long createdAt;
}
