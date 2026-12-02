package meeting_room_booking_system.service;

import meeting_room_booking_system.dtos.user_dtos.AuthResponse;
import meeting_room_booking_system.entities.User;
import meeting_room_booking_system.exception_handling.BadRequest400Exception;
import meeting_room_booking_system.exception_handling.Unauthorized401Exception;
import meeting_room_booking_system.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class GoogleAuthService {
    private static final String CERTS = "https://www.googleapis.com/oauth2/v3/certs";

    private final String clientId;
    private final JwtDecoder decoder;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    @Autowired
    public GoogleAuthService (@Value ("${app.google.client-id}") String clientId, UserRepository userRepository, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this(clientId, NimbusJwtDecoder.withJwkSetUri(CERTS).build(), userRepository, passwordEncoder, tokenService);
    } // end of constructor for dependency injection

    // lets the tests plug in a decoder with their own key
    GoogleAuthService (String clientId, JwtDecoder decoder, UserRepository userRepository, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.clientId = clientId;
        this.decoder = decoder;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        if (decoder instanceof NimbusJwtDecoder nimbus) {
            nimbus.setJwtValidator(validator());
        } // end of if body
    } // end of constructor

    public String clientId () {
        return clientId;
    } // end of client id method

    // an ID token only counts if it was issued by Google, for this app, still valid, and for a verified email
    private OAuth2TokenValidator<Jwt> validator () {
        OAuth2TokenValidator<Jwt> timestamps = new JwtTimestampValidator();
        OAuth2TokenValidator<Jwt> claims = jwt -> {
            boolean issuer = List.of("https://accounts.google.com", "accounts.google.com").contains(jwt.getIssuer() == null ? "" : jwt.getIssuer().toString());
            boolean audience = jwt.getAudience() != null && jwt.getAudience().contains(clientId);
            boolean verified = Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified"));

            return issuer && audience && verified ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new org.springframework.security.oauth2.core.OAuth2Error("invalid_token", "Invalid Google token", null));
        };

        return jwt -> {
            OAuth2TokenValidatorResult first = timestamps.validate(jwt);
            return first.hasErrors() ? first : claims.validate(jwt);
        };
    } // end of validator method

    @Transactional
    public AuthResponse login (String credential) {
        if (clientId.isBlank()) {
            throw new BadRequest400Exception("Google sign-in is not configured");
        } // end of if body

        Jwt jwt;

        try {
            jwt = decoder.decode(credential);
        } catch (JwtException exception) {
            throw new Unauthorized401Exception("Google sign-in failed. Please try again.");
        } // end of catch body

        String email = jwt.getClaimAsString("email");

        if (email == null || email.isBlank()) {
            throw new Unauthorized401Exception("Google sign-in failed. Please try again.");
        } // end of if body

        User user = userRepository.findByEmailIgnoreCase(email);

        if (user == null) {
            String name = jwt.getClaimAsString("name");
            // Google accounts get a random password nobody knows, so they can only sign in through Google
            user = userRepository.save(new User(name == null || name.isBlank() ? email : name, email, passwordEncoder.encode(UUID.randomUUID().toString())));
        } // end of if body

        return tokenService.issue(user);
    } // end of login method
} // end of class body
