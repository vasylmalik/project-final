package com.javarush.jira.profile.internal.web;

import com.javarush.jira.AbstractControllerTest;
import com.javarush.jira.profile.ProfileTo;
import com.javarush.jira.profile.internal.ProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.ResultMatcher;

import java.util.stream.Stream;

import static com.javarush.jira.common.util.JsonUtil.readValue;
import static com.javarush.jira.common.util.JsonUtil.writeValue;
import static com.javarush.jira.login.internal.web.UserTestData.*;
import static com.javarush.jira.profile.internal.web.ProfileRestController.REST_URL;
import static com.javarush.jira.profile.internal.web.ProfileTestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProfileRestControllerTest extends AbstractControllerTest {
    @Autowired
    private ProfileRepository repository;

    @Test
    @WithUserDetails(USER_MAIL)
    void getExistingProfile() throws Exception {
        perform(get(REST_URL))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(USER_ID))
                .andExpect(profileContent(USER_PROFILE_TO));
    }

    @Test
    @WithUserDetails(GUEST_MAIL)
    void getReturnsAnEmptyProfileWithoutPersistingIt() throws Exception {
        perform(get(REST_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(GUEST_ID))
                .andExpect(profileContent(GUEST_PROFILE_EMPTY_TO));
        assertThat(repository.findById(GUEST_ID)).isEmpty();
    }

    @Test
    @WithUserDetails(USER_MAIL)
    void updateExistingProfile() throws Exception {
        perform(put(REST_URL).contentType(MediaType.APPLICATION_JSON).content(writeValue(getUpdatedTo())))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        PROFILE_MATCHER.assertMatch(repository.findById(USER_ID).orElseThrow(), getUpdated(USER_ID));
    }

    @Test
    @WithUserDetails(GUEST_MAIL)
    void updateCreatesProfile() throws Exception {
        ProfileTo newProfile = getNewTo();
        newProfile.setId(GUEST_ID);
        perform(put(REST_URL).contentType(MediaType.APPLICATION_JSON).content(writeValue(newProfile)))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        PROFILE_MATCHER.assertMatch(repository.findById(GUEST_ID).orElseThrow(), getNew(GUEST_ID));
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "PUT"})
    void rejectsUnauthenticatedRequests(String verb) throws Exception {
        HttpMethod method = HttpMethod.valueOf(verb);
        var request = request(method, REST_URL);
        if (method == HttpMethod.PUT) {
            request.contentType(MediaType.APPLICATION_JSON).content(writeValue(getUpdatedTo()));
        }
        perform(request)
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.instance").value(REST_URL));
    }

    @Test
    @WithUserDetails(USER_MAIL)
    void rejectsInvalidPayload() throws Exception {
        var before = repository.findById(USER_ID).orElseThrow();
        perform(put(REST_URL).contentType(MediaType.APPLICATION_JSON).content(writeValue(getInvalidTo())))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.invalid_params['mailNotifications[]']").isString())
                .andExpect(jsonPath("$.invalid_params['contacts[].value']").isString());
        PROFILE_MATCHER.assertMatch(repository.findById(USER_ID).orElseThrow(), before);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidUpdates")
    @WithUserDetails(USER_MAIL)
    void rejectsInvalidUpdateWithoutChangingProfiles(String scenario, String payload, String error) throws Exception {
        var userBefore = repository.findById(USER_ID).orElseThrow();
        var adminBefore = repository.findById(ADMIN_ID).orElseThrow();
        perform(put(REST_URL).contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail", containsString(error)));
        PROFILE_MATCHER.assertMatch(repository.findById(USER_ID).orElseThrow(), userBefore);
        PROFILE_MATCHER.assertMatch(repository.findById(ADMIN_ID).orElseThrow(), adminBefore);
    }

    private static Stream<Arguments> invalidUpdates() {
        ProfileTo wrongProfileId = getUpdatedTo();
        wrongProfileId.setId(ADMIN_ID);
        String wrongContactId = """
                {"mailNotifications":[],"contacts":[{"id":%d,"code":"tg","value":"newTg"}]}
                """.formatted(ADMIN_ID);
        return Stream.of(
                Arguments.of("foreign profile ID", writeValue(wrongProfileId), "ProfileTo must has id=" + USER_ID),
                Arguments.of("foreign contact ID", wrongContactId, "ContactTo must has id=" + USER_ID),
                Arguments.of("unknown notification", writeValue(getWithUnknownNotificationTo()), "WrongNotification"),
                Arguments.of("unknown contact", writeValue(getWithUnknownContactTo()), "WrongContactCode"));
    }

    @Test
    @WithUserDetails(USER_MAIL)
    void rejectsContactContainingHtml() throws Exception {
        var before = repository.findById(USER_ID).orElseThrow();
        perform(put(REST_URL).contentType(MediaType.APPLICATION_JSON)
                .content(writeValue(getWithContactHtmlUnsafeTo())))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.invalid_params['contacts[].value']").isString());
        PROFILE_MATCHER.assertMatch(repository.findById(USER_ID).orElseThrow(), before);
    }

    private static ResultMatcher profileContent(ProfileTo expected) {
        return result -> assertThat(readValue(result.getResponse().getContentAsString(), ProfileTo.class))
                .isEqualTo(expected);
    }
}
