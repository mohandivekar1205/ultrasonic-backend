package com.ultrasonic.demo.repository;

import com.ultrasonic.demo.entity.ChannelSubscriber;
import com.ultrasonic.demo.entity.ChannelSubscriberId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ChannelSubscriberRepository extends JpaRepository<ChannelSubscriber, ChannelSubscriberId> {
    List<ChannelSubscriber> findByUserId(UUID userId);
    List<ChannelSubscriber> findByChannelId(UUID channelId);
    long countByChannelId(UUID channelId);
    boolean existsByChannelIdAndUserId(UUID channelId, UUID userId);
}
