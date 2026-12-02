package meeting_room_booking_system.service;

import jakarta.transaction.Transactional;
import meeting_room_booking_system.dtos.user_dtos.AuthResponse;
import meeting_room_booking_system.dtos.user_dtos.DeleteUserRequest;
import meeting_room_booking_system.dtos.user_dtos.UserLoginRequest;
import meeting_room_booking_system.dtos.user_dtos.UserRequest;
import meeting_room_booking_system.entities.User;
import meeting_room_booking_system.exception_handling.Conflict409Exception;
import meeting_room_booking_system.exception_handling.Forbidden403Exception;
import meeting_room_booking_system.exception_handling.NotFound404Exception;
import meeting_room_booking_system.exception_handling.Unauthorized401Exception;
import meeting_room_booking_system.repository.UserRepository;
import meeting_room_booking_system.security.LoginAttemptService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

@Service // tells Spring to manage this class as a Service component, it's mandatory!
public class UserService {
    // for dependency injection, makes it easier to inject than manually with pure java, like myself did with the database connection through JDBC.
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final LoginAttemptService loginAttemptService;
    // checked when the email does not exist, so a wrong email takes as long as a wrong password and does not reveal which emails are registered
    private final String unknownUserHash;

    public UserService (UserRepository userRepository, PasswordEncoder passwordEncoder, TokenService tokenService, LoginAttemptService loginAttemptService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.loginAttemptService = loginAttemptService;
        this.unknownUserHash = passwordEncoder.encode("unknown-user");
    } // end of constructor for dependency injection

    // REALLY IMPORTANT ANNOTATION
    // Manages database transactions declaratively, ensuring that a set of operations is executed as a single unit of work.
    // If all operations within the method or class complete without errors, Spring performs a commit (confirms the changes in the database).
    // If an unchecked exception (RuntimeException) occurs, Spring triggers a rollback (undoes all changes made during that transaction).
    @Transactional
    public void saveUser (UserRequest userRequest) {
        // a second account with the same email makes findByEmail fail and locks both out of login
        if (userRepository.existsByEmailIgnoreCase(userRequest.email())) {
            throw new Conflict409Exception("An account with this email already exists");
        } // end of if body

        User user = new User(userRequest.name().trim(), userRequest.email().trim(), passwordEncoder.encode(userRequest.password()));
        userRepository.save(user);
    } // end of save user method

    @Transactional
    public void deleteUser (DeleteUserRequest request, Long requesterId) {
        if (!request.id().equals(requesterId)) {
            throw new Forbidden403Exception("You can only delete your own account");
        } // end of if body

        User user = userRepository.findById(request.id()).orElseThrow(() -> new NotFound404Exception("User not found"));

        userRepository.delete(user);
    } // end of delete user method

    @Transactional
    public AuthResponse login (UserLoginRequest request) {
        String attemptKey = request.email().trim().toLowerCase(Locale.ROOT);
        loginAttemptService.checkAllowed(attemptKey);

        User user = userRepository.findByEmailIgnoreCase(request.email().trim());
        String stored = user == null ? unknownUserHash : user.getPassword();
        boolean legacy = !stored.startsWith("$2"); // accounts created before BCrypt was added still hold the plain password
        boolean matches = legacy
                ? MessageDigest.isEqual(stored.getBytes(StandardCharsets.UTF_8), request.password().getBytes(StandardCharsets.UTF_8))
                : passwordEncoder.matches(request.password(), stored);

        if (user == null || !matches) {
            loginAttemptService.failed(attemptKey);
            throw new Unauthorized401Exception("Please enter a valid email and password.");
        } // end of if body

        if (legacy) {
            user.setPassword(passwordEncoder.encode(request.password())); // upgrade to BCrypt on the first sign in
        } // end of if body

        loginAttemptService.succeeded(attemptKey);
        return tokenService.issue(user);
    } // end of login method
} // end of class body
