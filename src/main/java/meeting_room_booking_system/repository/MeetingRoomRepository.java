package meeting_room_booking_system.repository;

import meeting_room_booking_system.entities.MeetingRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface MeetingRoomRepository extends JpaRepository <MeetingRoom, Long> {
    MeetingRoom findByRoomNumber (Integer roomNumber); // findBy in spring returns an Entity

    Boolean existsByIdAndRoomNumber (Long id, Integer roomNumber); // existBy returns a boolean

    void deleteByIdAndRoomNumber (Long id, Integer roomNumber);

    // matches by room number, the same way createReservation checks for a clash
    @Query ("select room from MeetingRoom room where not exists (select 1 from Reservation reservation where reservation.room.roomNumber = room.roomNumber and reservation.startDateTime < :end and reservation.endDateTime > :start)")
    List <MeetingRoom> findAvailable (LocalDateTime start, LocalDateTime end);
}