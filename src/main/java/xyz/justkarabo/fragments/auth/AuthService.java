package xyz.justkarabo.fragments.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import xyz.justkarabo.fragments.config.AppProperties;
import xyz.justkarabo.fragments.config.JwtConfig;
import xyz.justkarabo.fragments.error.ApiException;

/** Single-author sign-in. Issues a short-lived bearer token on success. */
@Service
public class AuthService {

    private final AppProperties properties;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final LoginThrottle throttle;
    private final Clock clock;

    public AuthService(
            AppProperties properties,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            LoginThrottle throttle,
            Clock clock) {
        this.properties = properties;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.throttle = throttle;
        this.clock = clock;
    }

    public LoginResponse login(LoginRequest request, String clientKey) {
        throttle.checkAllowed(clientKey);

        // Always run the hash comparison, so a wrong username takes as long as a wrong password.
        boolean usernameMatches = MessageDigest.isEqual(
                request.username().getBytes(StandardCharsets.UTF_8),
                properties.auth().username().getBytes(StandardCharsets.UTF_8));
        boolean passwordMatches = passwordMatches(request.password());

        System.out.println("Username matches: " + usernameMatches);
System.out.println("Password matches: " + passwordMatches);

        if (!(usernameMatches && passwordMatches)) {
            throttle.recordFailure(clientKey);
            // One message for both cases: do not reveal which part was wrong.
            throw ApiException.unauthorized("Invalid username or password.");
        }

        throttle.reset(clientKey);
        return issueToken(properties.auth().username());
    }

    private boolean passwordMatches(String rawPassword) {
        try {
            return passwordEncoder.matches(rawPassword, properties.auth().passwordHash());
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }

    private LoginResponse issueToken(String subject) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.jwt().ttl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .subject(subject)
                .issuedAt(now)
                .expiresAt(expiresAt)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new LoginResponse(token, "Bearer", expiresAt);
    }
}
