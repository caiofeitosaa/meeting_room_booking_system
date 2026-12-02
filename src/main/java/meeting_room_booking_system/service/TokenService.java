package meeting_room_booking_system.service;

import meeting_room_booking_system.dtos.user_dtos.AuthResponse;
import meeting_room_booking_system.dtos.user_dtos.UserResponse;
import meeting_room_booking_system.entities.User;
import meeting_room_booking_system.security.SecurityConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

// shortcut: one access token with no refresh token and no server-side revocation, so signing out only forgets the token in the browser; add refresh tokens when the lifetime needs to be shorter.
@Service
public class TokenService {
    private final JwtEncoder jwtEncoder;
    private final Duration lifetime;

    public TokenService (JwtEncoder jwtEncoder, @Value ("${app.jwt.expiration-minutes}") long minutes) {
        this.jwtEncoder = jwtEncoder;
        this.lifetime = Duration.ofMinutes(minutes);
    } // end of constructor for dependency injection

    public AuthResponse issue (User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecurityConfig.ISSUER)
                .subject(String.valueOf(user.getId()))
                .issuedAt(now)
                .expiresAt(now.plus(lifetime))
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        return new AuthResponse(token, UserResponse.userResponse(user));
    } // end of issue method
} // end of class body
