package meeting_room_booking_system.dtos.user_dtos;

import jakarta.validation.constraints.NotBlank;

public record GoogleLoginRequest (
        @NotBlank (message = "Please provide the Google credential")
        String credential
) {}
