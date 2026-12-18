package com.makers.spintheglobe.feature;

import com.makers.spintheglobe.config.TestSecurityConfiguration;
import com.makers.spintheglobe.model.User;
import com.makers.spintheglobe.repository.SavesRepository;
import com.makers.spintheglobe.repository.UserRepository;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

@ActiveProfiles("test")
@Import(TestSecurityConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class HolidayPickerTest {

    @LocalServerPort
    int port;

    @Autowired
    UserRepository userRepository;

    @Autowired
    SavesRepository savesRepository;

    BrowserHelper browserHelper;
    Page page;
    User testUser;

    @BeforeEach
    public void setup() {

        browserHelper = new BrowserHelper(port);
        page = browserHelper.page();

        testUser = new User(
                TestSecurityConfiguration.TEST_USER_EMAIL, true);

        userRepository.save(testUser);
    }

    @AfterEach
    public void tearDown() {
        savesRepository.deleteAll(
                savesRepository.findByUserIdOrderByCreatedAtDescIdDesc(
                        testUser.getId()));
        userRepository.delete(testUser);



        browserHelper.close();
    }

    // test user can submit the form
    @Test
    public void testUserCanSubmitHolidayForm() {

        browserHelper.visit("/holidayPicker");

        page.locator("[name='budget']").selectOption("Under £500");
        page.locator("[name='weather']").selectOption("Hot");
        page.locator("[name='travelHours']").fill("3");
        page.locator("[name='month']").selectOption("7");

        page.locator("button:has-text('Find my holiday')").click();

        assertThat(page.locator("h1")).hasText("Your Perfect Match");
        assertThat(page.locator(".match-score")).containsText("% Match");
    }

    // test the correct destination is recommended
    @Test
    public void testCorrectDestinationIsRecommended() {

        browserHelper.visit("/holidayPicker");

        page.locator("[name='budget']").selectOption("Under £500");
        page.locator("[name='weather']").selectOption("Hot");
        page.locator("[name='travelHours']").fill("3");
        page.locator("[name='month']").selectOption("7");

        page.locator("[name='beach']").fill("4");
        page.locator("[name='city']").fill("5");
        page.locator("[name='outdoors']").fill("3");
        page.locator("[name='culture']").fill("4");
        page.locator("[name='wellness']").fill("3");

        page.locator("main button[type='submit']").click();

        assertThat(page.locator(".winner-content h2")).hasText("Lisbon");
        assertThat(page.locator(".match-score")).hasText("100% Match");
    }

    // test user has to enter a budget
    @Test
    public void testCannotSubmitWithoutBudget() {

        browserHelper.visit("/holidayPicker");

        page.locator("[name='weather']").selectOption("Hot");
        page.locator("[name='travelHours']").fill("3");
        page.locator("[name='month']").selectOption("7");

        page.locator("main button[type='submit']").click();

        assertThat(page.locator("h1")).hasText("Find your holiday");

        assertThat(page.locator("select[name='budget']:invalid"))
                .isVisible();
    }

    // test cannot enter invalid times
    @Test
    public void testCannotEnterInvalidTravelTime() {

        browserHelper.visit("/holidayPicker");

        page.locator("[name='budget']").selectOption("Under £500");
        page.locator("[name='weather']").selectOption("Hot");
        page.locator("[name='month']").selectOption("7");

        page.locator("[name='travelHours']").fill("25");

        page.locator("main button[type='submit']").click();

        assertThat(page.locator("h1")).hasText("Find your holiday");

        assertThat(page.locator("[name='travelHours']:invalid"))
                .isVisible();

        page.locator("[name='travelHours']").fill("0");

        page.locator("main button[type='submit']").click();

        assertThat(page.locator("[name='travelHours']:invalid"))
                .isVisible();
    }


}
