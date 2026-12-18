package com.makers.spintheglobe.controller.group;

import com.makers.spintheglobe.model.User;
import com.makers.spintheglobe.model.group.GroupAnswerForm;
import com.makers.spintheglobe.model.group.GroupMember;
import com.makers.spintheglobe.model.group.TripGroup;
import com.makers.spintheglobe.service.InvitationService;
import com.makers.spintheglobe.service.UserService;
import com.makers.spintheglobe.service.GroupAnswerService;
import com.makers.spintheglobe.service.group.GroupResultsService;
import com.makers.spintheglobe.service.group.GroupService;
import java.util.List;
import java.util.Set;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class GroupController {
    private final GroupService groupService;
    private final UserService userService;
    private final GroupAnswerService answerService;
    private final InvitationService invitationService;

    public GroupController(GroupService groupService, UserService userService,
                           GroupAnswerService answerService, InvitationService invitationService) {
        this.groupService = groupService;
        this.userService = userService;
        this.answerService = answerService;
        this.invitationService = invitationService;
    }

    @GetMapping("/groups")
    public String myGroups(@AuthenticationPrincipal OidcUser oidcUser, Model model) {
        User user = userService.getCurrentUser(oidcUser);
        model.addAttribute("groups", groupService.getMyGroups(user));
        return "groups";
    }

    @PostMapping("/groups")
    public String createGroup(@AuthenticationPrincipal OidcUser oidcUser,
                              @RequestParam String name, Model model) {
        User user = userService.getCurrentUser(oidcUser);
        if (name.isBlank() || name.length() > 100) {
            model.addAttribute("groups", groupService.getMyGroups(user));
            model.addAttribute("error", "Group name must be between 1 and 100 characters.");
            return "groups";
        }
        TripGroup group = groupService.createGroup(name, user);
        return "redirect:/groups/" + group.getId();
    }

    @GetMapping("/groups/{id}")
    public String viewGroup(@PathVariable Long id,
                            @AuthenticationPrincipal OidcUser oidcUser, Model model) {
        User user = userService.getCurrentUser(oidcUser);
        TripGroup group = groupService.getGroupForMember(id, user);
        List<GroupMember> members = groupService.getActiveMembers(group);
        Set<Long> answeredIds = answerService.getAnsweredUserIds(group);

        long answeredCount = members.stream()
                .filter(m -> answeredIds.contains(m.getUser().getId()))
                .count();

        model.addAttribute("group", group);
        model.addAttribute("members", members);
        model.addAttribute("isOwner", group.getOwner().getId().equals(user.getId()));
        model.addAttribute("answeredIds", answeredIds);
        model.addAttribute("answeredCount", answeredCount);
        model.addAttribute("hasAnswered", answeredIds.contains(user.getId()));
        model.addAttribute("canShowResults", answeredCount >= GroupResultsService.MIN_ANSWERS);
        model.addAttribute("minAnswers", GroupResultsService.MIN_ANSWERS);
        model.addAttribute("pendingInvites", invitationService.getPendingForGroup(group));
        return "group";
    }

    @PostMapping("/groups/{id}/leave")
    public String leaveGroup(@PathVariable Long id, @AuthenticationPrincipal OidcUser oidcUser) {
        groupService.leaveGroup(id, userService.getCurrentUser(oidcUser));
        return "redirect:/groups";
    }

    @GetMapping("/groups/{id}/answer")
    public String answerForm(@PathVariable Long id,
                             @AuthenticationPrincipal OidcUser oidcUser, Model model) {
        User user = userService.getCurrentUser(oidcUser);
        TripGroup group = groupService.getGroupForMember(id, user);
        model.addAttribute("group", group);
        model.addAttribute("answers", answerService.getForm(group, user));
        return "groupAnswer";
    }

    @PostMapping("/groups/{id}/answer")
    public String saveAnswers(@PathVariable Long id,
                              @ModelAttribute("answers") GroupAnswerForm answers,
                              @AuthenticationPrincipal OidcUser oidcUser, Model model) {
        User user = userService.getCurrentUser(oidcUser);
        TripGroup group = groupService.getGroupForMember(id, user);

        String error = answerService.validate(answers);
        if (error != null) {
            model.addAttribute("group", group);
            model.addAttribute("error", error);
            return "groupAnswer";
        }
        answerService.saveAnswers(group, user, answers);
        return "redirect:/groups/" + id;
    }

    @PostMapping("/groups/{id}/invite")
    public String invite(@PathVariable Long id, @RequestParam String email,
                         @AuthenticationPrincipal OidcUser oidcUser,
                         RedirectAttributes redirectAttributes) {
        User user = userService.getCurrentUser(oidcUser);
        TripGroup group = groupService.getGroupForMember(id, user);

        String error = invitationService.sendInvite(group, user, email);
        if (error != null) {
            redirectAttributes.addFlashAttribute("inviteError", error);
        } else {
            redirectAttributes.addFlashAttribute("inviteSuccess", "Invite sent to " + email.trim() + ".");
        }
        return "redirect:/groups/" + id;
    }

    @PostMapping("/groups/{id}/transfer")
    public String transferOwnership(@PathVariable Long id, @RequestParam Long newOwnerId,
                                    @AuthenticationPrincipal OidcUser oidcUser,
                                    RedirectAttributes redirectAttributes) {
        TripGroup group = groupService.transferOwnership(id, userService.getCurrentUser(oidcUser), newOwnerId);
        redirectAttributes.addFlashAttribute("groupMessage",
                group.getOwner().getUsername() + " is now the owner.");
        return "redirect:/groups/" + id;
    }

    @PostMapping("/groups/{id}/remove")
    public String removeMember(@PathVariable Long id, @RequestParam Long memberId,
                               @AuthenticationPrincipal OidcUser oidcUser,
                               RedirectAttributes redirectAttributes) {
        User removed = groupService.removeMember(id, userService.getCurrentUser(oidcUser), memberId);
        redirectAttributes.addFlashAttribute("groupMessage",
                removed.getUsername() + " was removed from the group.");
        return "redirect:/groups/" + id;
    }
}