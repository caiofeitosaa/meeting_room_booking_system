package meeting_room_booking_system.repository;

import meeting_room_booking_system.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
    User findByEmailIgnoreCase (String email);

    boolean existsByEmailIgnoreCase (String email);

    void deleteById (Long id);
} // end of user repository body
