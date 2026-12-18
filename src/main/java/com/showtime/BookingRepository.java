package com.showtime;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select booking from Booking booking where booking.id = :id")
	Optional<Booking> findByIdForUpdate(@Param("id") Long id);

	List<Booking> findAllByCustomerEmailOrderByCreatedAtDesc(String customerEmail);

	java.util.Optional<Booking> findByGatewayOrderId(String gatewayOrderId);

	@Modifying
	@Query("""
			update Booking booking set booking.status = :expired
			where booking.event.id = :eventId and booking.status in :holdStatuses
				and booking.holdExpiresAt <= :now
			""")
	int expireHoldsForEvent(@Param("eventId") Long eventId,
			@Param("holdStatuses") List<BookingStatus> holdStatuses,
			@Param("expired") BookingStatus expired, @Param("now") LocalDateTime now);
}
