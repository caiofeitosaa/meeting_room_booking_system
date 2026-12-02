package meeting_room_booking_system.service;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import meeting_room_booking_system.dtos.user_dtos.AuthResponse;
import meeting_room_booking_system.dtos.user_dtos.DeleteUserRequest;
import meeting_room_booking_system.dtos.user_dtos.UserLoginRequest;
import meeting_room_booking_system.dtos.user_dtos.UserRequest;
import meeting_room_booking_system.entities.User;
import meeting_room_booking_system.exception_handling.BadRequest400Exception;
import meeting_room_booking_system.exception_handling.Forbidden403Exception;
import meeting_room_booking_system.exception_handling.TooManyRequests429Exception;
import meeting_room_booking_system.exception_handling.Unauthorized401Exception;
import meeting_room_booking_system.repository.UserRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "app.jwt.secret=test-secret-test-secret-test-secret-123")
@Transactional // rolls everything back after each test
class AuthServiceTests {
    private static final String CLIENT_ID = "test-client.apps.googleusercontent.com";
    private static RSAKey googleKey;

    @Autowired private UserService userService;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private TokenService tokenService;
    @Autowired private JwtDecoder jwtDecoder;

    @BeforeAll
    static void createGoogleKey () throws Exception {
        googleKey = new RSAKeyGenerator(2048).generate();
    } // end of create key method

    private GoogleAuthService googleService (String clientId) throws Exception {
        return new GoogleAuthService(clientId, NimbusJwtDecoder.withPublicKey(googleKey.toRSAPublicKey()).build(), userRepository, passwordEncoder, tokenService);
    } // end of google service method

    private String googleToken (String issuer, String audience, Object emailVerified, Instant expiresAt, String email) {
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).audience(List.of(audience)).subject("123")
                .claim("email", email).claim("email_verified", emailVerified).claim("name", "Gina Google")
                .issuedAt(expiresAt.minusSeconds(3600)).expiresAt(expiresAt).build();

        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(googleKey)))
                .encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    } // end of google token method

    private String validGoogleToken (String email) {
        return googleToken("https://accounts.google.com", CLIENT_ID, true, Instant.now().plusSeconds(600), email);
    } // end of valid google token method

    private AuthResponse login (String email, String password) {
        return userService.login(new UserLoginRequest(email, password));
    } // end of login method

    @Test
    void passwordIsStoredAsBcryptAndLoginReturnsAToken () {
        userService.saveUser(new UserRequest("Ana", "ana@auth.test", "correct-horse"));
        String stored = userRepository.findByEmailIgnoreCase("ana@auth.test").getPassword();
        assertTrue(stored.startsWith("$2"));
        assertNotEquals("correct-horse", stored);

        AuthResponse auth = login("ANA@auth.test", "correct-horse"); // email is case-insensitive
        assertEquals(auth.user().id().toString(), jwtDecoder.decode(auth.token()).getSubject());
        assertThrows(Unauthorized401Exception.class, () -> login("ana@auth.test", "wrong-password"));
        assertThrows(Unauthorized401Exception.class, () -> login("nobody@auth.test", "correct-horse"));
    } // end of bcrypt test

    @Test
    void plainPasswordsFromOldAccountsAreUpgradedOnLogin () {
        userRepository.save(new User("Old", "old@auth.test", "plain-secret"));
        login("old@auth.test", "plain-secret");
        assertTrue(userRepository.findByEmailIgnoreCase("old@auth.test").getPassword().startsWith("$2"));
        login("old@auth.test", "plain-secret");
    } // end of legacy test

    @Test
    void accountIsLockedAfterFiveFailures () {
        userService.saveUser(new UserRequest("Lia", "lia@auth.test", "correct-horse"));
        for (int i = 0; i < 5; i++) {
            assertThrows(Unauthorized401Exception.class, () -> login("lia@auth.test", "wrong-password"));
        } // end of for body
        assertThrows(TooManyRequests429Exception.class, () -> login("lia@auth.test", "correct-horse"));
    } // end of lockout test

    @Test
    void usersCanOnlyDeleteThemselves () {
        userService.saveUser(new UserRequest("Dan", "dan@auth.test", "correct-horse"));
        Long id = userRepository.findByEmailIgnoreCase("dan@auth.test").getId();
        assertThrows(Forbidden403Exception.class, () -> userService.deleteUser(new DeleteUserRequest(id), id + 1));
        userService.deleteUser(new DeleteUserRequest(id), id);
        assertNull(userRepository.findByEmailIgnoreCase("dan@auth.test"));
    } // end of delete test

    @Test
    void googleLoginCreatesTheAccountOnceAndReusesIt () throws Exception {
        GoogleAuthService google = googleService(CLIENT_ID);
        AuthResponse first = google.login(validGoogleToken("gina@auth.test"));
        AuthResponse second = google.login(validGoogleToken("GINA@auth.test"));
        assertEquals("Gina Google", first.user().name());
        assertEquals(first.user().id(), second.user().id());
        assertThrows(Unauthorized401Exception.class, () -> login("gina@auth.test", "")); // nobody knows its password
    } // end of google login test

    @Test
    void googleTokensThatAreNotForThisAppAreRejected () throws Exception {
        GoogleAuthService google = googleService(CLIENT_ID);
        Instant valid = Instant.now().plusSeconds(600);
        List<String> bad = List.of(
                googleToken("https://accounts.google.com", "someone-else", true, valid, "x@auth.test"),
                googleToken("https://evil.example.com", CLIENT_ID, true, valid, "x@auth.test"),
                googleToken("https://accounts.google.com", CLIENT_ID, false, valid, "x@auth.test"),
                googleToken("https://accounts.google.com", CLIENT_ID, true, Instant.now().minusSeconds(600), "x@auth.test"),
                validGoogleToken("x@auth.test") + "tampered",
                "not-a-token");
        for (String token : bad) {
            assertThrows(Unauthorized401Exception.class, () -> google.login(token));
        } // end of for body
        assertNull(userRepository.findByEmailIgnoreCase("x@auth.test"));
        assertThrows(BadRequest400Exception.class, () -> googleService("").login(validGoogleToken("x@auth.test")));
    } // end of rejected google tokens test
} // end of class body
