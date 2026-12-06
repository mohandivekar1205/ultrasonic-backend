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
public class BroadcastDto {
    private UUID id;
    private String name;
    private String description;
    private UUID createdBy;
    private long memberCount;
    private String avatarLetter;
    private long createdAt;
}
