package meeting_room_booking_system.dtos.user_dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserLoginRequest (
        @NotBlank (message = "Please enter your email address.")
        @Size (max = 80, message = "Your email must be maximum 80 characters long")
        @Email (message = "Please enter a valid email")
        String email,

        // no minimum here, so accounts created before the 8 character rule can still sign in
        @NotBlank (message = "Please enter your password.")
        @Size (max = 72, message = "Your password must be maximum 72 characters long")
        String password
) {}
