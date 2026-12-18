package projectjava;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BookedSeatRepository extends JpaRepository<BookedSeat, Long> {
	List<BookedSeat> findAllByEventId(Long eventId);

	long countByEventId(Long eventId);
}
