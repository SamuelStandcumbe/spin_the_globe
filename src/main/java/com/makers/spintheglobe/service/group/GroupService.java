package com.makers.spintheglobe.service.group;

import com.makers.spintheglobe.model.group.GroupMember;
import com.makers.spintheglobe.model.group.GroupOwnershipTransfer;
import com.makers.spintheglobe.model.group.TripGroup;
import com.makers.spintheglobe.model.User;
import com.makers.spintheglobe.repository.group.GroupMemberRepository;
import com.makers.spintheglobe.repository.group.GroupOwnershipTransferRepository;
import com.makers.spintheglobe.repository.group.TripGroupRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GroupService {
    private final TripGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final GroupOwnershipTransferRepository transferRepository;

    public GroupService(TripGroupRepository groupRepository,
                        GroupMemberRepository memberRepository,
                        GroupOwnershipTransferRepository transferRepository) {
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.transferRepository = transferRepository;
    }
    @Transactional // means that the group and the owners membership are saved together, or not at all
    public TripGroup createGroup(String name, User owner) {
        TripGroup group = new TripGroup();
        group.setName(name.trim());
        group.setOwner(owner);
        groupRepository.save(group);

        GroupMember membership = new GroupMember();
        membership.setGroup(group);
        membership.setUser(owner);
        membership.setRole("OWNER");
        memberRepository.save(membership);

        return group;
    }

    public List<TripGroup> getMyGroups(User user) {
        return memberRepository.findByUserAndLeftAtIsNull(user).stream()
                .map(GroupMember::getGroup)
                .toList();
    }

    public TripGroup getGroupForMember(Long groupId, User user) {
        TripGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        memberRepository.findByGroupAndUserAndLeftAtIsNull(group, user)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return group;
    }

    public List<GroupMember> getActiveMembers(TripGroup group) {
        return memberRepository.findByGroupAndLeftAtIsNull(group);
    }

    @Transactional
    public void leaveGroup(Long groupId, User user) {
        TripGroup group = getGroupForMember(groupId, user);
        if (group.getOwner().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The owner can't leave their own group");
        }
        GroupMember membership = memberRepository.findByGroupAndUserAndLeftAtIsNull(group, user).orElseThrow();
        membership.setLeftAt(LocalDateTime.now());
        memberRepository.save(membership);
    }

    /** Hands the group to another current member. All or nothing: roles, owner and history change together. */
    @Transactional
    public TripGroup transferOwnership(Long groupId, User currentOwner, Long newOwnerUserId) {
        TripGroup group = getGroupForMember(groupId, currentOwner); // 404 if not a member

        if (!group.getOwner().getId().equals(currentOwner.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (currentOwner.getId().equals(newOwnerUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You're already the owner");
        }

        GroupMember newOwnerMembership = memberRepository
                .findByGroupAndUser_IdAndLeftAtIsNull(group, newOwnerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        GroupMember oldOwnerMembership = memberRepository
                .findByGroupAndUserAndLeftAtIsNull(group, currentOwner)
                .orElseThrow();

        oldOwnerMembership.setRole("MEMBER");
        newOwnerMembership.setRole("OWNER");
        group.setOwner(newOwnerMembership.getUser());

        memberRepository.save(oldOwnerMembership);
        memberRepository.save(newOwnerMembership);
        groupRepository.save(group);

        GroupOwnershipTransfer transfer = new GroupOwnershipTransfer();
        transfer.setGroup(group);
        transfer.setFromUser(currentOwner);
        transfer.setToUser(newOwnerMembership.getUser());
        transferRepository.save(transfer);

        return group;
    }

    /** Owner removes another member. Keeps the row (sets left_at + removed_by) for analytics. */
    @Transactional
    public User removeMember(Long groupId, User owner, Long memberUserId) {
        TripGroup group = getGroupForMember(groupId, owner); // 404 if not a member

        if (!group.getOwner().getId().equals(owner.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (owner.getId().equals(memberUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can't remove yourself");
        }

        GroupMember membership = memberRepository
                .findByGroupAndUser_IdAndLeftAtIsNull(group, memberUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        membership.setLeftAt(LocalDateTime.now());
        membership.setRemovedBy(owner);
        memberRepository.save(membership);

        return membership.getUser();
    }
}