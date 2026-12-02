package meeting_room_booking_system.controller;

import meeting_room_booking_system.dtos.user_dtos.AuthResponse;
import meeting_room_booking_system.dtos.user_dtos.DeleteUserRequest;
import meeting_room_booking_system.dtos.user_dtos.UserLoginRequest;
import meeting_room_booking_system.dtos.user_dtos.UserRequest;
import meeting_room_booking_system.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

@RestController
@RequestMapping ("/users")
public class UserController {
    // for dependency injection
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    } // end of constructor

    @PostMapping ("/create")
    public void createUser (@Valid @RequestBody UserRequest newUser) {
        userService.saveUser(newUser);
    } // end of save user method

    @DeleteMapping ("/delete")
    public void deleteUser (@Valid @RequestBody DeleteUserRequest request, @AuthenticationPrincipal Jwt jwt) {
        userService.deleteUser(request, Long.valueOf(jwt.getSubject()));
    } // end of delete user method

    @PostMapping ("/login")
    public ResponseEntity <AuthResponse> loginUser (@Valid @RequestBody UserLoginRequest request) {
        return ResponseEntity.ok(userService.login(request));
    } // end of login method
} // end of class body
