package meeting_room_booking_system.dtos.user_dtos;

import jakarta.validation.constraints.NotNull;

public record DeleteUserRequest (
        @NotNull (message = "Please provide a user id")
        Long id
) {}
