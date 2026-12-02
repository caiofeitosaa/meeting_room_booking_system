package meeting_room_booking_system.exception_handling;

// error 429
public class TooManyRequests429Exception extends RuntimeException {
    public TooManyRequests429Exception(String message) {
        super(message);
    } // end of constructor
} // end of class body
