package com.ultrasonic.demo.repository;

import com.ultrasonic.demo.entity.Channel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ChannelRepository extends JpaRepository<Channel, UUID> {
    List<Channel> findByNameContainingIgnoreCaseOrderByCreatedAtDesc(String name);
    List<Channel> findAllByOrderByCreatedAtDesc();
}
