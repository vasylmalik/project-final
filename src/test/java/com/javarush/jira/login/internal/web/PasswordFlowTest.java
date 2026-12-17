package com.javarush.jira.login.internal.web;

import com.javarush.jira.AbstractControllerTest;
import com.javarush.jira.login.internal.passwordreset.ResetData;
import com.javarush.jira.mail.MailService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpSession;

import static com.javarush.jira.login.internal.web.UserTestData.USER_MAIL;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PasswordFlowTest extends AbstractControllerTest {
    @MockBean private MailService mailService;

    @Test
    void resetSessionCarriesTheChallengeAndNewPasswordCanSignIn() throws Exception {
        MockHttpSession session = new MockHttpSession();
        perform(post("/ui/password/reset").session(session).with(csrf()).param("email", USER_MAIL))
                .andExpect(redirectedUrl("/view/login"));
        ResetData reset = (ResetData) session.getAttribute("token");
        perform(get("/ui/password/change").session(session).param("token", reset.getToken()))
                .andExpect(status().isOk());
        String password = java.util.UUID.randomUUID().toString();
        perform(post("/ui/password/save").session(session).with(csrf())
                .param("token", reset.getToken()).param("password", password))
                .andExpect(redirectedUrl("/view/login"));
        perform(post("/view/login").with(csrf()).param("username", USER_MAIL).param("password", password))
                .andExpect(cookie().httpOnly("JWT_TOKEN", true));
    }
}
