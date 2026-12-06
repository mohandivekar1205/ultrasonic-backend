package com.ultrasonic.demo.repository;

import com.ultrasonic.demo.entity.ChatRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChatRequestRepository extends JpaRepository<ChatRequest, UUID> {

    Optional<ChatRequest> findBySenderIdAndReceiverId(UUID senderId, UUID receiverId);

    @Query("SELECT cr FROM ChatRequest cr WHERE (cr.senderId = :u1 AND cr.receiverId = :u2) OR (cr.senderId = :u2 AND cr.receiverId = :u1)")
    List<ChatRequest> findAllBetweenUsers(@Param("u1") UUID u1, @Param("u2") UUID u2);

    @Query("SELECT CASE WHEN COUNT(cr) > 0 THEN true ELSE false END FROM ChatRequest cr WHERE ((cr.senderId = :u1 AND cr.receiverId = :u2) OR (cr.senderId = :u2 AND cr.receiverId = :u1)) AND cr.status = 'ACCEPTED'")
    boolean existsAcceptedBetween(@Param("u1") UUID u1, @Param("u2") UUID u2);

    @Query("SELECT cr FROM ChatRequest cr LEFT JOIN FETCH cr.sender LEFT JOIN FETCH cr.receiver WHERE cr.receiverId = :receiverId AND cr.status = :status ORDER BY cr.createdAt DESC")
    List<ChatRequest> findByReceiverIdAndStatusWithUsers(@Param("receiverId") UUID receiverId, @Param("status") String status);

    @Query("SELECT cr FROM ChatRequest cr LEFT JOIN FETCH cr.sender LEFT JOIN FETCH cr.receiver WHERE cr.senderId = :senderId AND cr.status = :status ORDER BY cr.createdAt DESC")
    List<ChatRequest> findBySenderIdAndStatusWithUsers(@Param("senderId") UUID senderId, @Param("status") String status);
}
