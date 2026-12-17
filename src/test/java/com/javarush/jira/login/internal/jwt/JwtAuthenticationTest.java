package com.javarush.jira.login.internal.jwt;

import com.javarush.jira.AbstractControllerTest;
import com.javarush.jira.login.AuthUser;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.Base64;

import static com.javarush.jira.login.internal.web.UserTestData.*;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class JwtAuthenticationTest extends AbstractControllerTest {

    @Autowired
    private JwtService jwtService;

    @Value("${secrets.jwt.key}")
    private String jwtSecret;

    @Test
    void validToken() throws Exception {
        perform(get("/api/profile")
                .header("Authorization",
                        "Bearer " + jwtService.generateToken(USER_ID)))
                .andExpect(status().isOk());
    }

    @Test
    void navigationTokenCannotBeUsedAsABearer() throws Exception {
        perform(get("/api/profile").header("Authorization", "Bearer " + jwtService.generateCookieToken(USER_ID)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidToken() throws Exception {
        perform(get("/api/profile")
                .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void missingToken() throws Exception {
        perform(get("/api/profile"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void insufficientPermissions() throws Exception {
        perform(get("/api/admin/users")
                .header("Authorization",
                        "Bearer " + jwtService.generateToken(USER_ID)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminPermissions() throws Exception {
        perform(get("/api/admin/users")
                .header("Authorization",
                        "Bearer " + jwtService.generateToken(ADMIN_ID)))
                .andExpect(status().isOk());
    }

    @Test
    void unknownUser() throws Exception {
        perform(get("/api/profile")
                .header("Authorization",
                        "Bearer " + jwtService.generateToken(999999L)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void webAuthentication() throws Exception {
        var result = perform(get("/")
                .cookie(new Cookie(
                        "JWT_TOKEN",
                        jwtService.generateCookieToken(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("authUser"))
                .andExpect(content().string(
                        containsString("name=\"jwt-token\""))).andReturn();
        String html = result.getResponse().getContentAsString();
        String jquery = "/static/jquery/js/jquery.min.js";
        org.assertj.core.api.Assertions.assertThat(html).containsOnlyOnce(jquery);
        org.assertj.core.api.Assertions.assertThat(html.indexOf(jquery)).isLessThan(html.indexOf("/static/js/auth.js"));
    }

    @Test
    void loginGeneratesJwt() throws Exception {
        perform(post("/view/login")
                .param("username", USER_MAIL)
                .param("password", user.getPassword())
                .with(csrf()))
                .andExpect(status().isFound())
                .andExpect(cookie().exists("JWT_TOKEN"))
                .andExpect(cookie().httpOnly("JWT_TOKEN", true));
    }

    @Test
    void logoutRemovesJwt() throws Exception {
        perform(post("/ui/logout")
                .cookie(new Cookie(
                        "JWT_TOKEN",
                        jwtService.generateCookieToken(USER_ID)))
                .with(csrf()))
                .andExpect(status().isFound())
                .andExpect(cookie().maxAge("JWT_TOKEN", 0));
    }

    @Test
    void invalidSignature() throws Exception {
        JwtService otherService = new JwtService(
                Base64.getEncoder().encodeToString(new byte[32])
        );

        perform(get("/api/profile")
                .header("Authorization",
                        "Bearer " + otherService.generateToken(USER_ID)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sessionAuthenticationRejected() throws Exception {
        AuthUser principal = new AuthUser(user);

        var authentication =
                UsernamePasswordAuthenticationToken.authenticated(
                        principal, null, principal.getAuthorities()
                );

        MockHttpSession session = new MockHttpSession();

        session.setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(authentication)
        );

        perform(get("/api/profile").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cookieOnlyApiAuthenticationRejected() throws Exception {
        perform(get("/api/profile")
                .cookie(new Cookie(
                        "JWT_TOKEN",
                        jwtService.generateCookieToken(USER_ID))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutWithoutCsrfRejected() throws Exception {
        perform(post("/ui/logout")
                .cookie(new Cookie(
                        "JWT_TOKEN",
                        jwtService.generateCookieToken(USER_ID))))
                .andExpect(status().isForbidden());
    }

    @Test
    void expiredTokenRejected() throws Exception {
        var key = new SecretKeySpec(
                Base64.getDecoder().decode(jwtSecret),
                "HmacSHA256"
        );

        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));

        Instant now = Instant.now();

        var claims = JwtClaimsSet.builder()
                .issuer("jirarush")
                .subject(String.valueOf(USER_ID))
                .issuedAt(now.minusSeconds(1200))
                .expiresAt(now.minusSeconds(300))
                .build();

        String expiredToken = encoder.encode(
                JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256).build(),
                        claims
                )
        ).getTokenValue();

        perform(get("/api/profile")
                .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());
    }
}