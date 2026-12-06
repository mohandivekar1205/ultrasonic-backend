package com.ultrasonic.demo.service;

import com.ultrasonic.demo.entity.Group;
import com.ultrasonic.demo.entity.GroupMember;
import com.ultrasonic.demo.entity.User;
import com.ultrasonic.demo.repository.GroupMemberRepository;
import com.ultrasonic.demo.repository.GroupRepository;
import com.ultrasonic.demo.repository.MessageRepository;
import com.ultrasonic.demo.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GroupServiceTest {

    @Mock
    private GroupRepository groupRepository;

    @Mock
    private GroupMemberRepository groupMemberRepository;

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private GroupService groupService;

    private User creator;
    private User member1;
    private User member2;

    @BeforeEach
    void setUp() {
        creator = new User();
        creator.setId(UUID.randomUUID());
        creator.setUsername("creator");

        member1 = new User();
        member1.setId(UUID.randomUUID());
        member1.setUsername("alice");

        member2 = new User();
        member2.setId(UUID.randomUUID());
        member2.setUsername("bob");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void setAuthenticatedUser(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user.getUsername(), null, List.of())
        );
        when(userRepository.findByUsername(user.getUsername())).thenReturn(Optional.of(user));
    }

    @Test
    void updateGroup_byNonCreator_throwsForbidden() {
        setAuthenticatedUser(member1);
        UUID groupId = UUID.randomUUID();
        Group group = new Group();
        group.setId(groupId);
        group.setName("Dev Room");
        group.setCreatedBy(creator.getId());

        when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> groupService.updateGroup(groupId, "New Name", "New desc", List.of(member2.getId())));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(groupMemberRepository, never()).delete(any());
    }

    @Test
    void updateGroup_byCreator_updatesNameAndSyncsMembers() {
        setAuthenticatedUser(creator);
        UUID groupId = UUID.randomUUID();
        Group group = new Group();
        group.setId(groupId);
        group.setName("Old Room");
        group.setCreatedBy(creator.getId());

        GroupMember gmCreator = new GroupMember();
        gmCreator.setGroupId(groupId);
        gmCreator.setUserId(creator.getId());

        GroupMember gm1 = new GroupMember();
        gm1.setGroupId(groupId);
        gm1.setUserId(member1.getId());

        when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
        when(groupRepository.save(any(Group.class))).thenAnswer(inv -> inv.getArgument(0));
        when(groupMemberRepository.findByGroupId(groupId)).thenReturn(List.of(gmCreator, gm1));

        Map<String, Object> result = groupService.updateGroup(groupId, "Updated Room", "Team context", List.of(member2.getId()));

        assertEquals("Updated Room", result.get("name"));
        assertEquals("Team context", result.get("description"));
        verify(groupMemberRepository).delete(gm1);
        verify(groupMemberRepository, never()).delete(gmCreator);
        verify(groupMemberRepository).save(argThat(gm -> gm.getUserId().equals(member2.getId())));
    }
}
