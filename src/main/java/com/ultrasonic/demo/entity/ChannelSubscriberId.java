package com.ultrasonic.demo.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChannelSubscriberId implements Serializable {
    private UUID channelId;
    private UUID userId;
}
