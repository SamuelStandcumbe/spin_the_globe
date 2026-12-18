package com.makers.spintheglobe.controller;

import com.makers.spintheglobe.model.Destination;
import com.makers.spintheglobe.model.MatchExplanation;
import com.makers.spintheglobe.model.Preferences;
import com.makers.spintheglobe.model.Recommendation;
import com.makers.spintheglobe.model.Saves;
import com.makers.spintheglobe.model.User;
import com.makers.spintheglobe.repository.SavesRepository;
import com.makers.spintheglobe.repository.UserRepository;
import com.makers.spintheglobe.service.DestinationScoringService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DestinationControllerTest {

    @Mock DestinationScoringService scoringService;
    @Mock UserRepository userRepository;
    @Mock SavesRepository savesRepository;
    @InjectMocks DestinationController controller;

    private final Preferences preferences = new Preferences("£500 to £999", "Hot", 4,
            6, 3, 4, 2, 5, 3);

    @Test
    void invalidPreferencesReturnToTheFormAndClearPendingSaves() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("pendingPassportSave", Map.of(1L, new Saves()));
        when(scoringService.validate(preferences)).thenReturn("Please choose a valid budget.");

        ModelAndView result = controller.findHoliday(null, session, preferences);

        assertThat(result.getViewName()).isEqualTo("holidayPicker");
        assertThat(result.getModel()).containsEntry("error", "Please choose a valid budget.");
        assertThat(session.getAttribute("pendingPassportSave")).isNull();
        verify(scoringService, never()).rank(any());
    }

    @Test
    void emptyRecommendationsShowNoResults() {
        when(scoringService.rank(preferences)).thenReturn(List.of());

        ModelAndView result = controller.findHoliday(null, new MockHttpSession(), preferences);

        assertThat(result.getViewName()).isEqualTo("NoResults");
        verifyNoInteractions(userRepository, savesRepository);
    }

    @Test
    void anonymousVisitorGetsRecommendationsWithoutSaveState() {
        Destination destination = destination(1L, "Lisbon", "Hot", 3);
        Recommendation recommendation = new Recommendation(destination, 91, false);
        when(scoringService.rank(preferences)).thenReturn(List.of(recommendation));
        when(scoringService.explain(destination, preferences))
                .thenReturn(new MatchExplanation(List.of("Sunny"), List.of("Far away")));
        MockHttpSession session = new MockHttpSession();

        ModelAndView result = controller.findHoliday(null, session, preferences);

        assertThat(result.getViewName()).isEqualTo("ResultsPage");
        assertThat(result.getModel()).containsEntry("recommendations", List.of(recommendation));
        assertThat(result.getModel()).containsEntry("savedDestinationIds", List.of());
        assertThat(result.getModel()).containsEntry("reasonsForMatches", List.of("Sunny"));
        assertThat(session.getAttribute("pendingPassportSave")).isNull();
        verifyNoInteractions(userRepository, savesRepository);
    }

    @Test
    void signedInVisitorGetsTopThreePendingSavesAndExistingSavedIds() {
        OAuth2User principal = principal("traveller@example.com");
        User user = new User("traveller@example.com", true);
        user.setId(42L);
        when(userRepository.findUserByUsername("traveller@example.com")).thenReturn(Optional.of(user));

        List<Recommendation> recommendations = List.of(
                new Recommendation(destination(1L, "Lisbon", "Hot", 3), 98, false),
                new Recommendation(destination(2L, "Rome", "Hot", 4), 90, false),
                new Recommendation(destination(3L, "Paris", "Cold", 5), 82, false),
                new Recommendation(destination(4L, "Oslo", "Cold", 6), 70, false));
        when(scoringService.rank(preferences)).thenReturn(recommendations);
        when(scoringService.explain(recommendations.getFirst().getDestination(), preferences))
                .thenReturn(new MatchExplanation(List.of(), List.of()));
        Destination previouslySaved = destination(9L, "Tokyo", "Hot", 8);
        Saves existingSave = new Saves();
        existingSave.setDestination(previouslySaved);
        when(savesRepository.findByUserIdOrderByCreatedAtDescIdDesc(42L)).thenReturn(List.of(existingSave));
        MockHttpSession session = new MockHttpSession();

        ModelAndView result = controller.findHoliday(principal, session, preferences);

        assertThat(result.getModel()).containsEntry("recommendations", recommendations.subList(0, 3));
        assertThat(result.getModel()).containsEntry("savedDestinationIds", List.of(9L));
        Map<?, ?> pendingSaves = (Map<?, ?>) session.getAttribute("pendingPassportSave");
        assertThat(pendingSaves).hasSize(3);
        assertThat(pendingSaves.containsKey(1L)).isTrue();
        assertThat(pendingSaves.containsKey(2L)).isTrue();
        assertThat(pendingSaves.containsKey(3L)).isTrue();
        Saves pendingLisbon = (Saves) pendingSaves.get(1L);
        assertThat(pendingLisbon.getUserId()).isEqualTo(42L);
        assertThat(pendingLisbon.getMatchPercentage()).isEqualTo(98);
        assertThat(pendingLisbon.getTravelMonth()).isEqualTo("JUNE");
        assertThat(pendingLisbon.getWeather()).isEqualTo("Hot");
        assertThat(pendingLisbon.getFlightDuration()).isEqualTo("3 hours");
        assertThat(pendingLisbon.getPreferences())
                .isEqualTo("beach=3, city=4, outdoors=2, culture=5, wellness=3");
    }

    @Test
    void signedInVisitorWithoutStoredUserGetsCreated() {
        OAuth2User principal = principal("new@example.com");
        when(userRepository.findUserByUsername("new@example.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(7L);
            return saved;
        });
        Destination destination = destination(5L, "Seoul", "Hot", 2);
        when(scoringService.rank(preferences)).thenReturn(List.of(new Recommendation(destination, 80, false)));
        when(scoringService.explain(destination, preferences)).thenReturn(new MatchExplanation(List.of(), List.of()));
        when(savesRepository.findByUserIdOrderByCreatedAtDescIdDesc(7L)).thenReturn(List.of());

        controller.findHoliday(principal, new MockHttpSession(), preferences);

        verify(userRepository).save(argThat(user -> user.getUsername().equals("new@example.com") && user.isEnabled()));
    }

    private static OAuth2User principal(String email) {
        OAuth2User principal = mock(OAuth2User.class);
        when(principal.getAttribute("email")).thenReturn(email);
        return principal;
    }

    private static Destination destination(Long id, String name, String weather, int hours) {
        Destination destination = new Destination();
        destination.setId(id);
        destination.setName(name);
        destination.setWeather(weather);
        destination.setTravelHours(hours);
        return destination;
    }
}