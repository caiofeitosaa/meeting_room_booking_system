package meeting_room_booking_system.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

@Configuration
public class SecurityConfig {
    public static final String ISSUER = "gather";

    @Bean
    public PasswordEncoder passwordEncoder () {
        return new BCryptPasswordEncoder();
    } // end of password encoder bean

    @Bean
    public SecretKey jwtKey (@Value ("${app.jwt.secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);

        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 characters long");
        } // end of if body

        return new SecretKeySpec(bytes, "HmacSHA256");
    } // end of jwt key bean

    @Bean
    public JwtEncoder jwtEncoder (SecretKey jwtKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtKey));
    } // end of jwt encoder bean

    @Bean
    public JwtDecoder jwtDecoder (SecretKey jwtKey) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtKey).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER)); // checks expiry and issuer
        return decoder;
    } // end of jwt decoder bean

    @Bean
    public SecurityFilterChain securityFilterChain (HttpSecurity http) throws Exception {
        http
                // no cookies are used for authentication (the token travels in the Authorization header), so there is no CSRF to defend against
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'self'; "
                                + "script-src 'self' https://accounts.google.com/gsi/client; "
                                // 'unsafe-inline' only for styles: the Google button injects an inline <style> whose content changes, so it cannot be pinned with a hash. Scripts stay locked to this site and Google.
                                + "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com https://accounts.google.com/gsi/style; "
                                + "font-src https://fonts.gstatic.com; "
                                + "img-src 'self' data: https://*.googleusercontent.com; "
                                + "connect-src 'self' https://accounts.google.com/gsi/; "
                                + "frame-src https://accounts.google.com/gsi/; "
                                + "object-src 'none'; base-uri 'self'; frame-ancestors 'none'"))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/app.js", "/styles.css", "/favicon.ico", "/error").permitAll()
                        .requestMatchers(HttpMethod.POST, "/users/create", "/users/login", "/auth/google").permitAll()
                        .requestMatchers(HttpMethod.GET, "/auth/config", "/rooms", "/rooms/available", "/rooms/search").permitAll()
                        .anyRequest().authenticated());

        return http.build();
    } // end of security filter chain bean
} // end of class body
