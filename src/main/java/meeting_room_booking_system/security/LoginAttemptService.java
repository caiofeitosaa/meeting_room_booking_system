package meeting_room_booking_system.security;

import meeting_room_booking_system.exception_handling.TooManyRequests429Exception;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Blocks password guessing: after 5 failures an email is locked for 15 minutes.
// shortcut: counters live in memory and per email, so they reset on restart and are not shared between instances; move to Redis or a gateway rate limit when running more than one instance.
@Component
public class LoginAttemptService {
    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK_TIME = Duration.ofMinutes(15);

    private record Entry (int failures, Instant first) {
        boolean expired () {
            return first.plus(LOCK_TIME).isBefore(Instant.now());
        } // end of expired method
    } // end of record body

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    public void checkAllowed (String key) {
        Entry entry = entries.get(key);

        if (entry != null && !entry.expired() && entry.failures() >= MAX_FAILURES) {
            throw new TooManyRequests429Exception("Too many failed attempts. Try again in a few minutes.");
        } // end of if body
    } // end of check method

    public void failed (String key) {
        if (entries.size() > 10_000) {
            entries.values().removeIf(Entry::expired);
        } // end of if body

        entries.compute(key, (k, entry) -> entry == null || entry.expired() ? new Entry(1, Instant.now()) : new Entry(entry.failures() + 1, entry.first()));
    } // end of failed method

    public void succeeded (String key) {
        entries.remove(key);
    } // end of succeeded method
} // end of class body
