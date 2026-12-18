package com.makers.spintheglobe.controller;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RoutingControllersTest {

    @Test
    void landingPageResolvesToIndex() {
        assertThat(new LandingPageController().index()).isEqualTo("index");
    }

    @Test
    void legacyResultsRouteRedirectsToHolidayPicker() {
        assertThat(new ResultsPageController().resultsPage()).isEqualTo("redirect:/holidayPicker");
    }

    @Test
    void locationRouteResolvesTheNamedTemplate() {
        assertThat(new LocationPageController().locationPage("Lisbon"))
                .isEqualTo("locations/Lisbon");
    }
}