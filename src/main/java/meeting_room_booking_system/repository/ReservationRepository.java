package meeting_room_booking_system.repository;

import meeting_room_booking_system.entities.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;


public interface ReservationRepository extends JpaRepository <Reservation, Long>{
    List <Reservation> findByRoom_RoomNumberAndStartDateTimeGreaterThanEqualAndStartDateTimeLessThan (
            Integer roomNumber, LocalDateTime start, LocalDateTime end);

    boolean existsByRoom_RoomNumberAndStartDateTimeLessThanAndEndDateTimeGreaterThan (Integer roomNumber, LocalDateTime end, LocalDateTime start);

    List <Reservation> findByUser_IdOrderByStartDateTime (Long userId);

    Optional <Reservation> findByIdAndUser_IdAndUser_Name (Long id, Long userId, String userName);
} // end of interface body
