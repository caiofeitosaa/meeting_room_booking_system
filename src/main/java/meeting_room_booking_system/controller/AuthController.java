package meeting_room_booking_system.controller;

import jakarta.validation.Valid;
import meeting_room_booking_system.dtos.user_dtos.AuthResponse;
import meeting_room_booking_system.dtos.user_dtos.GoogleLoginRequest;
import meeting_room_booking_system.service.GoogleAuthService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping ("/auth")
public class AuthController {
    private final GoogleAuthService googleAuthService;

    public AuthController (GoogleAuthService googleAuthService) {
        this.googleAuthService = googleAuthService;
    } // end of constructor for dependency injection

    // the web page asks for the client id so it can show the Google button only when sign-in is configured
    @GetMapping ("/config")
    public Map<String, String> config () {
        return Map.of("googleClientId", googleAuthService.clientId());
    } // end of config method

    @PostMapping ("/google")
    public AuthResponse googleLogin (@Valid @RequestBody GoogleLoginRequest request) {
        return googleAuthService.login(request.credential());
    } // end of google login method
} // end of class body
