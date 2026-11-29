package com.ultrasonic.demo.repository;

import com.ultrasonic.demo.entity.Message;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    Optional<Message> findFirstByConversationIdOrderByCreatedAtDesc(UUID conversationId);

    Optional<Message> findFirstByGroupIdOrderByCreatedAtDesc(UUID groupId);

    Optional<Message> findFirstByChannelIdOrderByCreatedAtDesc(UUID channelId);

    Optional<Message> findFirstByBroadcastIdOrderByCreatedAtDesc(UUID broadcastId);

    @Query("SELECT m FROM Message m LEFT JOIN FETCH m.sender WHERE m.conversationId = :conversationId AND m.createdAt < :timestamp ORDER BY m.createdAt DESC")
    List<Message> findByConversationIdAndCreatedAtBefore(
            @Param("conversationId") UUID conversationId, 
            @Param("timestamp") LocalDateTime timestamp, 
            Pageable pageable);

    @Query("SELECT m FROM Message m LEFT JOIN FETCH m.sender WHERE m.conversationId = :conversationId AND m.createdAt > :timestamp ORDER BY m.createdAt ASC")
    List<Message> findByConversationIdAndCreatedAtAfter(
            @Param("conversationId") UUID conversationId, 
            @Param("timestamp") LocalDateTime timestamp);

    @Query("SELECT m FROM Message m LEFT JOIN FETCH m.sender WHERE m.groupId = :groupId AND m.createdAt < :timestamp ORDER BY m.createdAt DESC")
    List<Message> findByGroupIdAndCreatedAtBefore(
            @Param("groupId") UUID groupId, 
            @Param("timestamp") LocalDateTime timestamp, 
            Pageable pageable);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.conversationId = :conversationId AND m.senderId <> :userId AND (m.deliveryStatus IS NULL OR m.deliveryStatus <> 'read')")
    long countUnreadConversationMessages(@Param("conversationId") UUID conversationId, @Param("userId") UUID userId);

    @Modifying
    @Query("UPDATE Message m SET m.deliveryStatus = 'read' WHERE m.conversationId = :conversationId AND m.senderId <> :userId AND (m.deliveryStatus IS NULL OR m.deliveryStatus <> 'read')")
    int markConversationAsRead(@Param("conversationId") UUID conversationId, @Param("userId") UUID userId);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.groupId = :groupId AND m.senderId <> :userId AND m.createdAt > :since")
    long countUnreadGroupMessages(@Param("groupId") UUID groupId, @Param("userId") UUID userId, @Param("since") LocalDateTime since);

    @Query("SELECT m FROM Message m LEFT JOIN FETCH m.sender WHERE m.channelId = :channelId AND m.createdAt < :timestamp ORDER BY m.createdAt DESC")
    List<Message> findByChannelIdAndCreatedAtBefore(
            @Param("channelId") UUID channelId,
            @Param("timestamp") LocalDateTime timestamp,
            Pageable pageable);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.channelId = :channelId AND m.senderId <> :userId AND m.createdAt > :since")
    long countUnreadChannelMessages(@Param("channelId") UUID channelId, @Param("userId") UUID userId, @Param("since") LocalDateTime since);

    @Query("SELECT m FROM Message m LEFT JOIN FETCH m.sender WHERE m.broadcastId = :broadcastId AND m.createdAt < :timestamp ORDER BY m.createdAt DESC")
    List<Message> findByBroadcastIdAndCreatedAtBefore(
            @Param("broadcastId") UUID broadcastId,
            @Param("timestamp") LocalDateTime timestamp,
            Pageable pageable);
}
