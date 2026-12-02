package meeting_room_booking_system.dtos.user_dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// DTOs defined as Java records use parentheses () to declare their components, instead of curly braces {} used in regular classes. The body of a record,
// if needed, is still defined using curly braces {}.
public record UserRequest (
        @NotBlank (message = "Please enter your name.")
        @Size(max=80, message = "The name must have a maximum of 80 characters")
        String name,

        @NotBlank (message = "Please enter your email address.")
        @Email (message = "Please enter a valid email.")
        @Size(max = 80, message = "The email must have a maximum of 80 characters")
        String email,

        // BCrypt only reads the first 72 bytes of a password
        @NotBlank (message = "Please enter your password.")
        @Size (min = 8, max = 72, message = "The password must have between 8 and 72 characters")
        String password
) {}
