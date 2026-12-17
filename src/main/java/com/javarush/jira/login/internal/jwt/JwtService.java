package com.javarush.jira.login.internal.jwt;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

@Service
public class JwtService {

    private static final String ISSUER = "jirarush";
    private static final Duration EXPIRATION = Duration.ofMinutes(15);

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;

    public JwtService(@Value("${secrets.jwt.key}") String secret) {
        byte[] keyBytes = Base64.getDecoder().decode(secret);

        if (keyBytes.length < 32) {
            throw new IllegalArgumentException(
                    "JWT secret must contain at least 32 bytes"
            );
        }

        SecretKey key = new SecretKeySpec(keyBytes, "HmacSHA256");

        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));

        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder
                .withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        jwtDecoder.setJwtValidator(
                JwtValidators.createDefaultWithIssuer(ISSUER)
        );

        this.decoder = jwtDecoder;
    }

    public String generateToken(long userId) {
        return issue(userId, "bearer", Duration.ofMinutes(5));
    }

    public String generateCookieToken(long userId) {
        return issue(userId, "navigation", EXPIRATION);
    }

    private String issue(long userId, String purpose, Duration lifetime) {
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(String.valueOf(userId))
                .issuedAt(now)
                .claim("purpose", purpose)
                .expiresAt(now.plus(lifetime))
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        return encoder.encode(JwtEncoderParameters.from(header, claims))
                .getTokenValue();
    }

    public long validateToken(String token, boolean bearer) {
        Jwt jwt = decoder.decode(token);

        if (!(bearer ? "bearer" : "navigation").equals(jwt.getClaimAsString("purpose"))
                || jwt.getExpiresAt() == null
                || !jwt.getExpiresAt().isAfter(Instant.now())
                || jwt.getSubject() == null) {
            throw new JwtException("Invalid JWT claims");
        }

        long userId = Long.parseLong(jwt.getSubject());

        if (userId <= 0) {
            throw new JwtException("Invalid user ID");
        }

        return userId;
    }
}