package com.javarush.jira.mail;

import com.javarush.jira.AbstractControllerTest;
import com.javarush.jira.login.UserTo;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class LocalizationTest extends AbstractControllerTest {

    @Autowired
    private MailService mailService;

    // TODO #11: Verify localized home page
    @ParameterizedTest
    @ValueSource(strings = {"en", "uk"})
    void localizeHomePage(String language) throws Exception {
        String expected = language.equals("uk")
                ? "Головна сторінка JiraRush"
                : "JiraRush Home page";

        perform(get("/").param("lang", language))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(expected)));
    }

    // TODO #11: Verify both localized email templates
    @ParameterizedTest
    @ValueSource(strings = {"en", "uk"})
    void localizeEmailTemplates(String language) {
        UserTo user = new UserTo(
                null,
                "test@example.com",
                "password",
                "Alex",
                "Test",
                "Alex"
        );

        Map<String, Object> params = Map.of(
                "user", user,
                "locale", Locale.forLanguageTag(language),
                "confirmationUrl", "http://localhost/confirm",
                "resetUrl", "http://localhost/reset"
        );

        String confirmation =
                mailService.getContent("email-confirmation.html", params);

        String reset =
                mailService.getContent("password-reset.html", params);

        if (language.equals("uk")) {
            assertThat(confirmation).contains("Підтвердити пошту");
            assertThat(reset).contains("Скинути пароль");
        } else {
            assertThat(confirmation).contains("Confirm email");
            assertThat(reset).contains("Reset password");
        }
    }
}