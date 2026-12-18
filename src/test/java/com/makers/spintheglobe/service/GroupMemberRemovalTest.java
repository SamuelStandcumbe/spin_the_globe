package com.makers.spintheglobe.service;

import com.makers.spintheglobe.model.User;
import com.makers.spintheglobe.model.group.GroupMember;
import com.makers.spintheglobe.model.group.TripGroup;
import com.makers.spintheglobe.repository.group.GroupMemberRepository;
import com.makers.spintheglobe.repository.group.GroupOwnershipTransferRepository;
import com.makers.spintheglobe.repository.group.TripGroupRepository;
import com.makers.spintheglobe.service.group.GroupService;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GroupMemberRemovalTest {

    @Mock TripGroupRepository groupRepository;
    @Mock GroupMemberRepository memberRepository;
    @Mock GroupOwnershipTransferRepository transferRepository;
    @InjectMocks GroupService groupService;

    private User sam;   // owner
    private User jo;    // member
    private TripGroup trip;
    private GroupMember samMembership;
    private GroupMember joMembership;

    @BeforeEach
    void setUp() {
        sam = new User("sam@example.com", true);
        sam.setId(1L);
        jo = new User("jo@example.com", true);
        jo.setId(2L);

        trip = new TripGroup();
        trip.setId(10L);
        trip.setOwner(sam);

        samMembership = membership(sam, "OWNER");
        joMembership = membership(jo, "MEMBER");

        when(groupRepository.findById(10L)).thenReturn(Optional.of(trip));
    }

    @Test
    void ownerCanRemoveAMember() {
        when(memberRepository.findByGroupAndUserAndLeftAtIsNull(trip, sam)).thenReturn(Optional.of(samMembership));
        when(memberRepository.findByGroupAndUser_IdAndLeftAtIsNull(trip, 2L)).thenReturn(Optional.of(joMembership));

        User removed = groupService.removeMember(10L, sam, 2L);

        assertThat(removed).isEqualTo(jo);
        assertThat(joMembership.getLeftAt()).isNotNull();
        assertThat(joMembership.getRemovedBy()).isEqualTo(sam);
        verify(memberRepository).save(joMembership);
    }

    @Test
    void nonOwnerGets403() {
        when(memberRepository.findByGroupAndUserAndLeftAtIsNull(trip, jo)).thenReturn(Optional.of(joMembership));

        assertStatus(() -> groupService.removeMember(10L, jo, 1L), HttpStatus.FORBIDDEN);
        verify(memberRepository, never()).save(any());
    }

    @Test
    void ownerCannotRemoveThemselves() {
        when(memberRepository.findByGroupAndUserAndLeftAtIsNull(trip, sam)).thenReturn(Optional.of(samMembership));

        assertStatus(() -> groupService.removeMember(10L, sam, 1L), HttpStatus.BAD_REQUEST);
        verify(memberRepository, never()).save(any());
    }

    @Test
    void removingSomeoneNotInTheGroupIs404() {
        when(memberRepository.findByGroupAndUserAndLeftAtIsNull(trip, sam)).thenReturn(Optional.of(samMembership));
        when(memberRepository.findByGroupAndUser_IdAndLeftAtIsNull(trip, 99L)).thenReturn(Optional.empty());

        assertStatus(() -> groupService.removeMember(10L, sam, 99L), HttpStatus.NOT_FOUND);
    }

    @Test
    void removedMemberLosesAccess() {
        when(memberRepository.findByGroupAndUserAndLeftAtIsNull(trip, sam)).thenReturn(Optional.of(samMembership));
        when(memberRepository.findByGroupAndUser_IdAndLeftAtIsNull(trip, 2L)).thenReturn(Optional.of(joMembership));
        // like the real query: only finds Jo while she hasn't left
        when(memberRepository.findByGroupAndUserAndLeftAtIsNull(trip, jo))
                .thenAnswer(call -> joMembership.getLeftAt() == null ? Optional.of(joMembership) : Optional.empty());

        groupService.removeMember(10L, sam, 2L);

        assertStatus(() -> groupService.getGroupForMember(10L, jo), HttpStatus.NOT_FOUND);
    }

    private GroupMember membership(User user, String role) {
        GroupMember m = new GroupMember();
        m.setGroup(trip);
        m.setUser(user);
        m.setRole(role);
        return m;
    }

    private void assertStatus(ThrowingCallable call, HttpStatus expected) {
        assertThatThrownBy(call)
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode()).isEqualTo(expected));
    }
}