package meeting_room_booking_system.dtos.reservation_dtos;

import jakarta.validation.constraints.NotNull;

public record DeleteReservationRequest (
        @NotNull (message = "Please provide a reservation id")
        Long id
) {}
