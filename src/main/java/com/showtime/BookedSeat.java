package com.showtime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "booked_seats", uniqueConstraints = @UniqueConstraint(
		name = "uk_booked_seat_event_label", columnNames = { "event_id", "seat_label" }))
public class BookedSeat {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "event_id", nullable = false)
	private Event event;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "booking_id", nullable = false)
	private Booking booking;

	@Column(name = "seat_label", nullable = false, length = 3)
	private String seatLabel;

	protected BookedSeat() {
	}

	public BookedSeat(Event event, Booking booking, String seatLabel) {
		this.event = event;
		this.booking = booking;
		this.seatLabel = seatLabel;
	}

	public String getSeatLabel() {
		return seatLabel;
	}
}
