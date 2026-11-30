package meeting_room_booking_system.dtos.reservation_dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record DeleteReservationRequest (
        @NotNull (message = "Please provide a reservation id")
        Long id,

        @NotNull (message = "Please provide a user id")
        Long userId,

        @NotBlank (message = "Please provide the user of the reservation")
        String userName
) {}
