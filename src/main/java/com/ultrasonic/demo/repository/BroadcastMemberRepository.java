package com.ultrasonic.demo.repository;

import com.ultrasonic.demo.entity.BroadcastMember;
import com.ultrasonic.demo.entity.BroadcastMemberId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BroadcastMemberRepository extends JpaRepository<BroadcastMember, BroadcastMemberId> {

    @Query("SELECT bm FROM BroadcastMember bm LEFT JOIN FETCH bm.user WHERE bm.broadcastId = :broadcastId ORDER BY bm.addedAt ASC")
    List<BroadcastMember> findByBroadcastIdWithUser(@Param("broadcastId") UUID broadcastId);

    List<BroadcastMember> findByBroadcastId(UUID broadcastId);

    long countByBroadcastId(UUID broadcastId);
}
