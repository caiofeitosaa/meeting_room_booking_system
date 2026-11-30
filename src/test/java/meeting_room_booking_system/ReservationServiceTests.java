package meeting_room_booking_system;

import jakarta.persistence.EntityManager;
import meeting_room_booking_system.dtos.meeting_room_dtos.MeetingRoomResponse;
import meeting_room_booking_system.dtos.reservation_dtos.DeleteReservationRequest;
import meeting_room_booking_system.dtos.user_dtos.UserRequest;
import meeting_room_booking_system.entities.MeetingRoom;
import meeting_room_booking_system.entities.Reservation;
import meeting_room_booking_system.entities.User;
import meeting_room_booking_system.exception_handling.BadRequest400Exception;
import meeting_room_booking_system.exception_handling.Conflict409Exception;
import meeting_room_booking_system.exception_handling.NotFound404Exception;
import meeting_room_booking_system.service.MeetingRoomService;
import meeting_room_booking_system.service.ReservationService;
import meeting_room_booking_system.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional // rolls everything back after each test
class ReservationServiceTests {
    // outside the 100-300 range, so it never matches a real room
    private static final Integer ROOM = 9901;

    @Autowired private EntityManager entityManager;
    @Autowired private ReservationService reservationService;
    @Autowired private MeetingRoomService meetingRoomService;
    @Autowired private UserService userService;

    private final LocalDateTime tenOClock = LocalDateTime.now(ZoneId.of("UTC")).plusDays(2).toLocalDate().atTime(10, 0);
    private User owner;
    private Reservation reservation;

    @BeforeEach
    void setUp () {
        owner = new User("Owner", "owner@test.invalid", "password");
        MeetingRoom room = new MeetingRoom(ROOM, 10, true);
        reservation = new Reservation(tenOClock, tenOClock.plusHours(2), owner, room);
        entityManager.persist(owner);
        entityManager.persist(room);
        entityManager.persist(reservation);
    } // end of set up method

    private boolean isFree (LocalDateTime start, LocalDateTime end) {
        return meetingRoomService.listAvailableMeetingRooms(start, end).stream().map(MeetingRoomResponse::roomNumber).anyMatch(ROOM::equals);
    } // end of is free method

    private void cancel (Long userId, String userName) {
        reservationService.deleteReservation(new DeleteReservationRequest(reservation.getId(), userId, userName));
    } // end of cancel method

    @Test
    void roomIsAvailableOnlyOutsideItsReservations () {
        assertTrue(isFree(tenOClock.minusHours(1), tenOClock));
        assertFalse(isFree(tenOClock.minusHours(1), tenOClock.plusHours(1)));
        assertFalse(isFree(tenOClock.plusHours(1), tenOClock.plusHours(3)));
        assertTrue(isFree(tenOClock.plusHours(2), tenOClock.plusHours(3)));
        assertThrows(BadRequest400Exception.class, () -> isFree(tenOClock, tenOClock));
    } // end of availability test

    @Test
    void ownerCancelsReservation () {
        assertEquals(1, reservationService.listReservationsByUser(owner.getId()).size());
        cancel(owner.getId(), "Owner");
        assertTrue(reservationService.listReservationsByUser(owner.getId()).isEmpty());
        assertTrue(isFree(tenOClock, tenOClock.plusHours(2)));
    } // end of cancel test

    @Test
    void otherUsersCannotCancel () {
        assertThrows(NotFound404Exception.class, () -> cancel(owner.getId() + 1, "Owner"));
        assertThrows(NotFound404Exception.class, () -> cancel(owner.getId(), "Someone else"));
    } // end of ownership test

    @Test
    void startedMeetingCannotBeCancelled () {
        reservation.setStartDateTime(LocalDateTime.now(ZoneId.of("UTC")).minusMinutes(1));
        assertThrows(BadRequest400Exception.class, () -> cancel(owner.getId(), "Owner"));
    } // end of started meeting test

    @Test
    void duplicateEmailIsRejected () {
        assertThrows(Conflict409Exception.class, () -> userService.saveUser(new UserRequest("Other", "owner@test.invalid", "password")));
    } // end of duplicate email test
} // end of class body
