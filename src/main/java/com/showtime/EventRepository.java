package com.showtime;

import java.util.Optional;
import java.util.List;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, Long> {
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select event from Event event where event.id = :id")
	Optional<Event> findByIdForUpdate(@Param("id") Long id);

	List<Event> findAllByCategoryIgnoreCase(String category);

	long countByCinemaIdAndCategoryIgnoreCase(Long cinemaId, String category);
}
