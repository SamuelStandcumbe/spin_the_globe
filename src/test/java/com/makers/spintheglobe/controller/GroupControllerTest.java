package com.makers.spintheglobe.controller;

import com.makers.spintheglobe.controller.group.GroupController;
import com.makers.spintheglobe.service.InvitationService;
import com.makers.spintheglobe.repository.UserRepository;
import com.makers.spintheglobe.config.SavingOidcUserService;
import com.makers.spintheglobe.config.SecurityConfig;
import com.makers.spintheglobe.model.User;
import com.makers.spintheglobe.model.group.GroupAnswerForm;
import com.makers.spintheglobe.model.group.GroupMember;
import com.makers.spintheglobe.model.group.TripGroup;
import com.makers.spintheglobe.service.GroupAnswerService;
import com.makers.spintheglobe.service.group.GroupService;
import com.makers.spintheglobe.service.UserService;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(GroupController.class)
@Import(SecurityConfig.class)
class GroupControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean GroupService groupService;
    @MockitoBean UserService userService;
    @MockitoBean GroupAnswerService answerService;
    @MockitoBean InvitationService invitationService;
    @MockitoBean UserRepository userRepository;

    // Needed by SecurityConfig, mocked so the test never contacts Zitadel
    @MockitoBean SavingOidcUserService savingOidcUserService;
    @MockitoBean ClientRegistrationRepository clientRegistrationRepository;

    private User sam;
    private TripGroup summerTrip;

    @BeforeEach
    void setUp() {
        sam = new User("sam@example.com", true);
        sam.setId(1L);

        summerTrip = new TripGroup();
        summerTrip.setId(5L);
        summerTrip.setName("Summer trip");
        summerTrip.setOwner(sam);

        when(userService.getCurrentUser(any())).thenReturn(sam);
    }

    private GroupMember ownerMembership() {
        GroupMember m = new GroupMember();
        m.setGroup(summerTrip);
        m.setUser(sam);
        m.setRole("OWNER");
        return m;
    }

    // ----- Security -----

    @Test
    void loggedOutUsersAreSentToLogIn() throws Exception {
        mockMvc.perform(get("/groups"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void postingWithoutACsrfTokenIsRejected() throws Exception {
        mockMvc.perform(post("/groups").with(oidcLogin()).param("name", "Summer trip"))
                .andExpect(status().isForbidden());
        verify(groupService, never()).createGroup(any(), any());
    }

    // ----- My groups -----

    @Test
    void myGroupsShowsTheUsersGroups() throws Exception {
        when(groupService.getMyGroups(sam)).thenReturn(List.of(summerTrip));

        mockMvc.perform(get("/groups").with(oidcLogin()))
                .andExpect(status().isOk())
                .andExpect(view().name("groups"))
                .andExpect(model().attribute("groups", List.of(summerTrip)));
    }

    // ----- Creating a group -----

    @Test
    void creatingAGroupRedirectsToTheNewGroup() throws Exception {
        when(groupService.createGroup("Summer trip", sam)).thenReturn(summerTrip);

        mockMvc.perform(post("/groups").with(oidcLogin()).with(csrf()).param("name", "Summer trip"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/groups/5"));
    }

    @Test
    void aBlankGroupNameShowsAnError() throws Exception {
        when(groupService.getMyGroups(sam)).thenReturn(List.of());

        mockMvc.perform(post("/groups").with(oidcLogin()).with(csrf()).param("name", "   "))
                .andExpect(status().isOk())
                .andExpect(view().name("groups"))
                .andExpect(model().attributeExists("error"));
        verify(groupService, never()).createGroup(any(), any());
    }

    // ----- Viewing a group -----

    @Test
    void membersCanViewTheirGroup() throws Exception {
        when(groupService.getGroupForMember(5L, sam)).thenReturn(summerTrip);
        when(groupService.getActiveMembers(summerTrip)).thenReturn(List.of(ownerMembership()));
        when(answerService.getAnsweredUserIds(summerTrip)).thenReturn(Set.of(1L));
        when(invitationService.getPendingForGroup(summerTrip)).thenReturn(List.of());

        mockMvc.perform(get("/groups/5").with(oidcLogin()))
                .andExpect(status().isOk())
                .andExpect(view().name("group"))
                .andExpect(model().attribute("isOwner", true))
                .andExpect(model().attribute("answeredCount", 1L))
                .andExpect(model().attribute("hasAnswered", true));
    }

    @Test
    void nonMembersGetA404() throws Exception {
        when(groupService.getGroupForMember(5L, sam))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

        mockMvc.perform(get("/groups/5").with(oidcLogin()))
                .andExpect(status().isNotFound());
    }

    // ----- Answering the form -----

    @Test
    void theAnswerFormShowsTheUsersAnswers() throws Exception {
        when(groupService.getGroupForMember(5L, sam)).thenReturn(summerTrip);
        when(answerService.getForm(summerTrip, sam)).thenReturn(new GroupAnswerForm());

        mockMvc.perform(get("/groups/5/answer").with(oidcLogin()))
                .andExpect(status().isOk())
                .andExpect(view().name("groupAnswer"))
                .andExpect(model().attributeExists("answers"));
    }

    @Test
    void validAnswersAreSavedAndRedirectBackToTheGroup() throws Exception {
        when(groupService.getGroupForMember(5L, sam)).thenReturn(summerTrip);
        when(answerService.validate(any())).thenReturn(null);

        mockMvc.perform(post("/groups/5/answer").with(oidcLogin()).with(csrf())
                        .param("budget", "£500 to £999")
                        .param("weather", "Hot")
                        .param("travelHours", "8")
                        .param("month", "7")
                        .param("beach", "4").param("city", "3").param("outdoors", "3")
                        .param("culture", "5").param("wellness", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/groups/5"));
        verify(answerService).saveAnswers(eq(summerTrip), eq(sam), any(GroupAnswerForm.class));
    }

    @Test
    void invalidAnswersShowTheFormAgainWithAnError() throws Exception {
        when(groupService.getGroupForMember(5L, sam)).thenReturn(summerTrip);
        when(answerService.validate(any())).thenReturn("Choose a budget.");

        mockMvc.perform(post("/groups/5/answer").with(oidcLogin()).with(csrf())
                        .param("weather", "Hot"))
                .andExpect(status().isOk())
                .andExpect(view().name("groupAnswer"))
                .andExpect(model().attribute("error", "Choose a budget."));
        verify(answerService, never()).saveAnswers(any(), any(), any());
    }

    // ---------- invites ----------

    @Test
    void ownerCanSendAnInvite() throws Exception {
        User owner = new User("sam@example.com", true);
        owner.setId(1L);
        TripGroup trip = new TripGroup();
        trip.setId(1L);
        trip.setOwner(owner);
        when(userService.getCurrentUser(any())).thenReturn(owner);
        when(groupService.getGroupForMember(1L, owner)).thenReturn(trip);
        when(invitationService.sendInvite(trip, owner, " jo@example.com ")).thenReturn(null);

        mockMvc.perform(post("/groups/1/invite").param("email", " jo@example.com ")
                        .with(oidcLogin()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/groups/1"))
                .andExpect(flash().attribute("inviteSuccess", "Invite sent to jo@example.com."));
    }

    @Test
    void inviteErrorIsShownOnTheGroupPage() throws Exception {
        User owner = new User("sam@example.com", true);
        owner.setId(1L);
        TripGroup trip = new TripGroup();
        trip.setId(1L);
        trip.setOwner(owner);
        when(userService.getCurrentUser(any())).thenReturn(owner);
        when(groupService.getGroupForMember(1L, owner)).thenReturn(trip);
        when(invitationService.sendInvite(trip, owner, "nobody@example.com"))
                .thenReturn("No one with that email has a Spin the Globe account yet.");

        mockMvc.perform(post("/groups/1/invite").param("email", "nobody@example.com")
                        .with(oidcLogin()).with(csrf()))
                .andExpect(redirectedUrl("/groups/1"))
                .andExpect(flash().attribute("inviteError",
                        "No one with that email has a Spin the Globe account yet."))
                .andExpect(flash().attributeCount(1));
    }

    @Test
    void nonOwnerCannotInvite() throws Exception {
        User member = new User("jo@example.com", true);
        member.setId(2L);
        TripGroup trip = new TripGroup();
        trip.setId(1L);
        when(userService.getCurrentUser(any())).thenReturn(member);
        when(groupService.getGroupForMember(1L, member)).thenReturn(trip);
        when(invitationService.sendInvite(eq(trip), eq(member), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));

        mockMvc.perform(post("/groups/1/invite").param("email", "alex@example.com")
                        .with(oidcLogin()).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void nonMemberCannotInvite() throws Exception {
        User stranger = new User("alex@example.com", true);
        when(userService.getCurrentUser(any())).thenReturn(stranger);
        when(groupService.getGroupForMember(1L, stranger))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

        mockMvc.perform(post("/groups/1/invite").param("email", "jo@example.com")
                        .with(oidcLogin()).with(csrf()))
                .andExpect(status().isNotFound());

        verify(invitationService, never()).sendInvite(any(), any(), any());
    }

    @Test
    void inviteWithoutCsrfIsBlocked() throws Exception {
        mockMvc.perform(post("/groups/1/invite").param("email", "jo@example.com").with(oidcLogin()))
                .andExpect(status().isForbidden());

        verify(invitationService, never()).sendInvite(any(), any(), any());
    }

    // ---------- transfer ownership ----------

    @Test
    void ownerCanTransferOwnership() throws Exception {
        User owner = new User("sam@example.com", true);
        owner.setId(1L);
        User jo = new User("jo@example.com", true);
        jo.setId(2L);
        TripGroup trip = new TripGroup();
        trip.setId(1L);
        trip.setOwner(jo); // what the service returns after the transfer
        when(userService.getCurrentUser(any())).thenReturn(owner);
        when(groupService.transferOwnership(1L, owner, 2L)).thenReturn(trip);

        mockMvc.perform(post("/groups/1/transfer").param("newOwnerId", "2")
                        .with(oidcLogin()).with(csrf()))
                .andExpect(redirectedUrl("/groups/1"))
                .andExpect(flash().attribute("groupMessage", "jo@example.com is now the owner."));
    }

    @Test
    void transferWithoutCsrfIsBlocked() throws Exception {
        mockMvc.perform(post("/groups/1/transfer").param("newOwnerId", "2").with(oidcLogin()))
                .andExpect(status().isForbidden());

        verify(groupService, never()).transferOwnership(any(), any(), any());
    }
    // ---------- remove member ----------

    @Test
    void ownerCanRemoveAMember() throws Exception {
        User owner = new User("sam@example.com", true);
        owner.setId(1L);
        User jo = new User("jo@example.com", true);
        jo.setId(2L);
        when(userService.getCurrentUser(any())).thenReturn(owner);
        when(groupService.removeMember(1L, owner, 2L)).thenReturn(jo);

        mockMvc.perform(post("/groups/1/remove").param("memberId", "2")
                        .with(oidcLogin()).with(csrf()))
                .andExpect(redirectedUrl("/groups/1"))
                .andExpect(flash().attribute("groupMessage", "jo@example.com was removed from the group."));
    }

    @Test
    void removeWithoutCsrfIsBlocked() throws Exception {
        mockMvc.perform(post("/groups/1/remove").param("memberId", "2").with(oidcLogin()))
                .andExpect(status().isForbidden());

        verify(groupService, never()).removeMember(any(), any(), any());
    }
}