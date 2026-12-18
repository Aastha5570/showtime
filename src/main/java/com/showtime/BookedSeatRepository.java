package com.showtime;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookedSeatRepository extends JpaRepository<BookedSeat, Long> {
	List<BookedSeat> findAllByEventId(Long eventId);

	@Query("""
			select seat.seatLabel from BookedSeat seat
			where seat.event.id = :eventId and (
				seat.booking.status = :confirmed
				or (seat.booking.status in :holdStatuses and seat.booking.holdExpiresAt > :now)
			)
			order by seat.seatLabel
			""")
	List<String> findActiveSeatLabels(@Param("eventId") Long eventId,
			@Param("confirmed") BookingStatus confirmed,
			@Param("holdStatuses") List<BookingStatus> holdStatuses,
			@Param("now") LocalDateTime now);

	@Query("""
			select count(seat) from BookedSeat seat
			where seat.event.id = :eventId and (
				seat.booking.status = :confirmed
				or (seat.booking.status in :holdStatuses and seat.booking.holdExpiresAt > :now)
			)
			""")
	long countActiveSeats(@Param("eventId") Long eventId,
			@Param("confirmed") BookingStatus confirmed,
			@Param("holdStatuses") List<BookingStatus> holdStatuses,
			@Param("now") LocalDateTime now);

	@Query("select seat.seatLabel from BookedSeat seat where seat.booking.id = :bookingId order by seat.seatLabel")
	List<String> findSeatLabelsByBookingId(@Param("bookingId") Long bookingId);

	@Modifying
	@Query("""
			delete from BookedSeat seat
			where seat.booking.id in (
				select booking.id from Booking booking
				where booking.event.id = :eventId and booking.status in :holdStatuses
					and booking.holdExpiresAt <= :now
			)
			""")
	int deleteExpiredHoldsForEvent(@Param("eventId") Long eventId,
			@Param("holdStatuses") List<BookingStatus> holdStatuses,
			@Param("now") LocalDateTime now);

	@Modifying
	@Query("delete from BookedSeat seat where seat.booking.id = :bookingId")
	int deleteAllForBooking(@Param("bookingId") Long bookingId);
}
