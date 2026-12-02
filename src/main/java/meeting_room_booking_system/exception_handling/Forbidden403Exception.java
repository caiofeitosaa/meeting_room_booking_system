package meeting_room_booking_system.exception_handling;

// error 403
public class Forbidden403Exception extends RuntimeException {
    public Forbidden403Exception(String message) {
        super(message);
    } // end of constructor
} // end of class body
