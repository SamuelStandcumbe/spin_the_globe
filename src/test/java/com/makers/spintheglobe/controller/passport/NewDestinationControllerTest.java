package com.makers.spintheglobe.controller.passport;

import com.makers.spintheglobe.model.Destination;
import com.makers.spintheglobe.repository.DestinationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NewDestinationControllerTest {

    @Mock DestinationRepository destinationRepository;
    @InjectMocks NewDestinationController controller;

    @Test
    void filtersByMaximumTravelTimeAndWeatherThenSortsByTravelTime() {
        Destination longWarm = destination(1L, "Lisbon", "Hot", 4);
        Destination shortWarm = destination(2L, "Rome", "HOT", 2);
        Destination shortCold = destination(3L, "Oslo", "Cold", 1);
        when(destinationRepository.findAll()).thenReturn(List.of(longWarm, shortCold, shortWarm));

        ModelAndView result = controller.allDestinations(null, 4, "hot");

        assertThat(result.getViewName()).isEqualTo("allDestinations");
        assertThat(result.getModel().get("filteredDestinations"))
                .isEqualTo(List.of(shortWarm, longWarm));
        assertThat(result.getModel()).containsEntry("selectedWeather", "hot");
        assertThat(result.getModel()).containsEntry("selectedHours", 4);
    }

    @Test
    void missingFiltersIncludeEveryDestinationAndPreserveEmptyWeatherSelection() {
        Destination longTrip = destination(1L, "Tokyo", "Hot", 12);
        Destination shortTrip = destination(2L, "Paris", "Cold", 2);
        when(destinationRepository.findAll()).thenReturn(List.of(longTrip, shortTrip));

        ModelAndView result = controller.allDestinations(null, null, "");

        assertThat(result.getModel().get("filteredDestinations")).isEqualTo(List.of(shortTrip, longTrip));
        assertThat(result.getModel()).containsEntry("selectedWeather", "");
        assertThat(result.getModel().get("selectedHours")).isNull();
    }

    @Test
    void filtersMayProduceNoDestinations() {
        when(destinationRepository.findAll()).thenReturn(List.of(destination(1L, "Rome", "Hot", 5)));

        ModelAndView result = controller.allDestinations(null, 2, "Cold");

        assertThat(result.getModel().get("filteredDestinations")).isEqualTo(List.of());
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