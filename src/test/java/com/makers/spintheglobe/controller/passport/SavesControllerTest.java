package com.makers.spintheglobe.controller.passport;

import com.makers.spintheglobe.model.Destination;
import com.makers.spintheglobe.model.Saves;
import com.makers.spintheglobe.model.User;
import com.makers.spintheglobe.repository.DestinationRepository;
import com.makers.spintheglobe.repository.SavesRepository;
import com.makers.spintheglobe.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.servlet.ModelAndView;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SavesControllerTest {

    @Mock SavesRepository savesRepository;
    @Mock UserRepository userRepository;
    private SavesController controller;

    private OAuth2User principal;

    @BeforeEach
    void setUp() {
        principal = mock(OAuth2User.class);
        lenient().when(principal.getAttribute("email")).thenReturn("traveller@example.com");
        User user = new User("traveller@example.com", true);
        user.setId(42L);
        lenient().when(userRepository.findUserByUsername("traveller@example.com")).thenReturn(Optional.of(user));
        controller = new SavesController(savesRepository, userRepository, mock(DestinationRepository.class));
    }

    @Test
    void pagesSelectsTheRequestedDestinationAndSetsNavigationState() {
        List<Saves> entries = List.of(save(1L, 11L), save(2L, 12L), save(3L, 13L));
        when(savesRepository.findByUserIdOrderByCreatedAtDescIdDesc(42L)).thenReturn(entries);

        ModelAndView result = controller.pages(principal, 0, 13L);

        assertThat(result.getViewName()).isEqualTo("passportPages");
        assertThat(result.getModel()).containsEntry("entries", List.of(entries.get(2)));
        assertThat(result.getModel()).containsEntry("currentPage", 2);
        assertThat(result.getModel()).containsEntry("totalPages", 3);
        assertThat(result.getModel()).containsEntry("hasPrevious", true);
        assertThat(result.getModel()).containsEntry("hasNext", false);
    }

    @Test
    void pageNumberIsClampedAndEmptyPassportsHaveNoNavigation() {
        List<Saves> entries = List.of(save(1L, 11L), save(2L, 12L));
        when(savesRepository.findByUserIdOrderByCreatedAtDescIdDesc(42L)).thenReturn(entries);

        ModelAndView lastPage = controller.pages(principal, 99, null);
        assertThat(lastPage.getModel()).containsEntry("currentPage", 1);
        assertThat(lastPage.getModel()).containsEntry("hasPrevious", true);
        assertThat(lastPage.getModel()).containsEntry("hasNext", false);

        when(savesRepository.findByUserIdOrderByCreatedAtDescIdDesc(42L)).thenReturn(List.of());
        ModelAndView empty = controller.pages(principal, 0, null);
        assertThat(empty.getModel()).containsEntry("entries", List.of());
        assertThat(empty.getModel()).containsEntry("totalPages", 0);
        assertThat(empty.getModel()).containsEntry("hasPrevious", false);
        assertThat(empty.getModel()).containsEntry("hasNext", false);
    }

    @Test
    void unknownDestinationSelectionRedirectsToTheGlobe() {
        when(savesRepository.findByUserIdOrderByCreatedAtDescIdDesc(42L))
                .thenReturn(List.of(save(1L, 11L)));

        ModelAndView result = controller.pages(principal, 0, 999L);

        assertThat(result.getViewName()).isEqualTo("redirect:/passport/globe");
    }

    @Test
    void addingPendingSavePersistsItAndConsumesTheSessionEntry() {
        Saves pending = save(1L, 11L);
        pending.setUserId(42L);
        MockHttpSession session = sessionWith(Map.of(11L, pending));
        when(savesRepository.existsByUserIdAndDestination_Id(42L, 11L)).thenReturn(false);

        String result = controller.add(principal, 11L, session);

        assertThat(result).isEqualTo("redirect:/passport/pages");
        verify(savesRepository).save(pending);
        assertThat(pendingSaves(session).containsKey(11L)).isFalse();
    }

    @Test
    void addingDuplicateDoesNotPersistButStillConsumesPendingEntry() {
        Saves pending = save(1L, 11L);
        pending.setUserId(42L);
        MockHttpSession session = sessionWith(Map.of(11L, pending));
        when(savesRepository.existsByUserIdAndDestination_Id(42L, 11L)).thenReturn(true);

        assertThat(controller.add(principal, 11L, session)).isEqualTo("redirect:/passport/pages");

        verify(savesRepository, never()).save(any(Saves.class));
        assertThat(pendingSaves(session).containsKey(11L)).isFalse();
    }

    @Test
    void missingOrUnknownPendingSavesRedirectToTheQuestionnaire() {
        MockHttpSession session = new MockHttpSession();
        assertThat(controller.add(principal, 11L, session)).isEqualTo("redirect:/holidayPicker");

        session.setAttribute("pendingPassportSave", Map.of(12L, save(1L, 12L)));
        assertThat(controller.add(principal, 11L, session)).isEqualTo("redirect:/holidayPicker");
        verify(savesRepository, never()).save(any(Saves.class));
    }

    @Test
    void pendingSaveOwnedByAnotherUserCannotBeAdded() {
        Saves pending = save(1L, 11L);
        pending.setUserId(99L);
        MockHttpSession session = sessionWith(Map.of(11L, pending));

        assertThat(controller.add(principal, 11L, session)).isEqualTo("redirect:/holidayPicker");

        verify(savesRepository, never()).save(any(Saves.class));
        assertThat(pendingSaves(session).containsKey(11L)).isTrue();
    }

    @Test
    void removeDeletesOnlyASaveBelongingToTheCurrentUser() {
        Saves owned = save(20L, 11L);
        when(savesRepository.findByIdAndUserId(20L, 42L)).thenReturn(Optional.of(owned));

        assertThat(controller.remove(principal, 20L)).isEqualTo("redirect:/passport/pages");
        verify(savesRepository).delete(owned);

        when(savesRepository.findByIdAndUserId(21L, 42L)).thenReturn(Optional.empty());
        controller.remove(principal, 21L);
        verify(savesRepository, times(1)).delete(owned);
    }

    private static Saves save(Long saveId, Long destinationId) {
        Saves save = new Saves();
        save.setId(saveId);
        save.setDestination(new Destination());
        save.getDestination().setId(destinationId);
        return save;
    }

    private static MockHttpSession sessionWith(Map<Long, Saves> pendingSaves) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("pendingPassportSave", new HashMap<>(pendingSaves));
        return session;
    }

    private static Map<?, ?> pendingSaves(MockHttpSession session) {
        return Objects.requireNonNull((Map<?, ?>) session.getAttribute("pendingPassportSave"));
    }
}