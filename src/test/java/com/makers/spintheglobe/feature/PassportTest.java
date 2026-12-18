package com.makers.spintheglobe.feature;

import com.makers.spintheglobe.config.TestSecurityConfiguration;
import com.makers.spintheglobe.model.User;
import com.makers.spintheglobe.repository.DestinationRepository;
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
import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("test")
@Import(TestSecurityConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class PassportTest {
    @LocalServerPort
    int port;

    @Autowired
    UserRepository userRepository;

    @Autowired
    SavesRepository savesRepository;

    @Autowired
    DestinationRepository destinationRepository;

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

    // submitting a form creates a database record in the saves database
    @Test
    public void testSubmittingFormCreatesDatabaseRecord() {
        browserHelper.visit("/holidayPicker");

        page.locator("[name='budget']").selectOption("Under £500");
        page.locator("[name='weather']").selectOption("Hot");
        page.locator("[name='travelHours']").fill("3");
        page.locator("[name='month']").selectOption("7");
        page.locator("button:has-text('Find my holiday')").click();

        page.waitForResponse("**/passport/add", () ->
                page.locator("button:has-text('Add to my passport')").first().click()
        );
        assertThat(savesRepository.count()).isEqualTo(1);
    }

    // check the passport retains the questionnaire answers and score
    @Test
    public void testPassportRetainsSubmittedFormAnswers() {
        browserHelper.visit("/holidayPicker");

        page.locator("[name='budget']").selectOption("Under £500");
        page.locator("[name='weather']").selectOption("Hot");
        page.locator("[name='travelHours']").fill("3");
        page.locator("[name='month']").selectOption("7");
        page.locator("button:has-text('Find my holiday')").click();

        page.waitForResponse("**/passport/add", () ->
                page.locator("button:has-text('Add to my passport')").first().click()
        );

        browserHelper.visit("/passport");
        assertThat(page.locator(".travel-detail:has-text('Climate') p")).hasText("Hot");
        assertThat(page.locator(".travel-detail:has-text('Travel month') p")).hasText("JULY");

    }

    // test the user can move pages on the passport
    @Test
    public void testPagesWorkCorrectlyOnPassport(){
        browserHelper.visit("/holidayPicker");

        page.locator("[name='budget']").selectOption("Under £500");
        page.locator("[name='weather']").selectOption("Hot");
        page.locator("[name='travelHours']").fill("3");
        page.locator("[name='month']").selectOption("7");
        page.locator("button:has-text('Find my holiday')").click();

        page.waitForResponse("**/passport/add", () ->
                page.locator("button:has-text('Add to my passport')").first().click()
        );
        page.waitForResponse("**/passport/add", () ->
                page.locator("button:has-text('Add to my passport')").last().click()
        );
        browserHelper.visit("/passport");

        assertThat(page.locator(".page-counter")).hasText("Destination 1 of 2");

        page.locator("a.next-page").click();
        assertThat(page.locator(".page-counter")).hasText("Destination 2 of 2");

        page.locator("a.previous-page").click();
        assertThat(page.locator(".page-counter")).hasText("Destination 1 of 2");
    }

    // checking the user can delete an entry from the passport
    @Test
    public void testUserCanDeleteSavedDestination(){
        browserHelper.visit("/holidayPicker");

        page.locator("[name='budget']").selectOption("Under £500");
        page.locator("[name='weather']").selectOption("Hot");
        page.locator("[name='travelHours']").fill("3");
        page.locator("[name='month']").selectOption("7");
        page.locator("button:has-text('Find my holiday')").click();

        page.waitForResponse("**/passport/add", () ->
                page.locator("button:has-text('Add to my passport')").first().click()
        );
        page.waitForResponse("**/passport/add", () ->
                page.locator("button:has-text('Add to my passport')").last().click()
        );
        browserHelper.visit("/passport");

        assertThat(page.locator(".page-counter")).hasText("Destination 1 of 2");

        page.waitForResponse("**/passport/*/remove", () ->
                page.locator("button.remove-button").click()
        );

        assertThat(page.locator(".page-counter")).hasText("Destination 1 of 1");
    }

    // testing that an empry passport displaus proerply
    @Test
    public void testEmptyPassportDisplaysCOrectly(){
        browserHelper.visit("/passport");

        assertThat(page.locator(".empty-passport h2").textContent())
                .isEqualTo("Your adventure starts here");
        assertThat(page.locator(".empty-passport a.primary-button").textContent().trim())
                .isEqualTo("Discover your first destination");
        assertThat(page.locator(".passport-spread").count()).isEqualTo(0);

    }

    // test user can only access their own passport
}
