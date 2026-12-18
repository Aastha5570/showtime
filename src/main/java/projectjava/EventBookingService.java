package projectjava;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EventBookingService {
	private static final int MAX_SEATS_PER_BOOKING = 8;
	private static final int HOLD_MINUTES = 5;
	private static final List<BookingStatus> ACTIVE_HOLD_STATUSES =
			List.of(BookingStatus.RESERVED, BookingStatus.PAYMENT_FAILED);

	private final EventRepository eventRepository;
	private final BookingRepository bookingRepository;
	private final BookedSeatRepository bookedSeatRepository;

	public EventBookingService(EventRepository eventRepository, BookingRepository bookingRepository,
			BookedSeatRepository bookedSeatRepository) {
		this.eventRepository = eventRepository;
		this.bookingRepository = bookingRepository;
		this.bookedSeatRepository = bookedSeatRepository;
	}

	@Transactional(readOnly = true)
	public List<EventSummary> getEvents() {
		LocalDateTime now = LocalDateTime.now();
		return eventRepository.findAll().stream()
				.map(event -> toSummary(event, Math.toIntExact(bookedSeatRepository.countActiveSeats(
						event.getId(), BookingStatus.CONFIRMED, ACTIVE_HOLD_STATUSES, now))))
				.toList();
	}

	@Transactional(readOnly = true)
	public EventDetails getEvent(Long eventId) {
		Event event = findEvent(eventId);
		List<String> bookedSeats = bookedSeatRepository.findActiveSeatLabels(
				eventId, BookingStatus.CONFIRMED, ACTIVE_HOLD_STATUSES, LocalDateTime.now());
		return new EventDetails(toSummary(event, bookedSeats.size()), bookedSeats);
	}

	@Transactional
	public SeatHold reserveSeats(Long eventId, String customerName, String customerEmail, List<String> seats) {
		if (seats.size() > MAX_SEATS_PER_BOOKING) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"A booking can contain at most " + MAX_SEATS_PER_BOOKING + " seats");
		}
		if (seats.stream().distinct().count() != seats.size()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The same seat cannot be selected more than once");
		}

		Event event = eventRepository.findByIdForUpdate(eventId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
		LocalDateTime now = LocalDateTime.now();
		bookedSeatRepository.deleteExpiredHoldsForEvent(eventId, ACTIVE_HOLD_STATUSES, now);
		bookingRepository.expireHoldsForEvent(eventId, ACTIVE_HOLD_STATUSES, BookingStatus.EXPIRED, now);
		Set<String> alreadyBooked = bookedSeatRepository.findActiveSeatLabels(
				eventId, BookingStatus.CONFIRMED, ACTIVE_HOLD_STATUSES, now).stream().collect(Collectors.toSet());
		List<String> unavailable = seats.stream().filter(alreadyBooked::contains).toList();
		if (!unavailable.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"These seats are no longer available: " + String.join(", ", unavailable));
		}
		if (alreadyBooked.size() + seats.size() > event.getCapacity()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "There are not enough seats remaining");
		}

		BigDecimal totalAmount = event.getPrice().multiply(BigDecimal.valueOf(seats.size()));
		LocalDateTime holdExpiresAt = now.plusMinutes(HOLD_MINUTES);
		Booking booking = bookingRepository.saveAndFlush(new Booking(event, customerName.trim(),
				customerEmail.trim().toLowerCase(Locale.ROOT), totalAmount, holdExpiresAt));
		bookedSeatRepository.saveAll(seats.stream().map(seat -> new BookedSeat(event, booking, seat)).toList());
		return new SeatHold(booking.getId(), event.getTitle(), seats, totalAmount,
				booking.getCustomerName(), booking.getCustomerEmail(), holdExpiresAt, BookingStatus.RESERVED);
	}

	@Transactional
	public PaymentResult processMockPayment(Long bookingId, boolean simulateSuccess) {
		Booking firstRead = bookingRepository.findById(bookingId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
		eventRepository.findByIdForUpdate(firstRead.getEvent().getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
		Booking booking = bookingRepository.findByIdForUpdate(bookingId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
		LocalDateTime now = LocalDateTime.now();

		if (booking.getStatus() == BookingStatus.CONFIRMED) {
			return toPaymentResult(booking);
		}
		if (booking.getStatus() == BookingStatus.EXPIRED
				|| booking.getHoldExpiresAt() == null || !booking.getHoldExpiresAt().isAfter(now)) {
			booking.expire();
			bookedSeatRepository.deleteAllForBooking(bookingId);
			return toPaymentResult(booking);
		}
		if (simulateSuccess) {
			booking.confirmPayment("MOCK-" + UUID.randomUUID(), now);
		} else {
			booking.markPaymentFailed();
		}
		return toPaymentResult(booking);
	}

	@Transactional(readOnly = true)
	public List<BookingView> getBookingsForEmail(String email) {
		String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
		LocalDateTime now = LocalDateTime.now();
		return bookingRepository.findAllByCustomerEmailOrderByCreatedAtDesc(normalizedEmail).stream()
				.map(booking -> toBookingView(booking, now))
				.toList();
	}

	private Event findEvent(Long eventId) {
		return eventRepository.findById(eventId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
	}

	private EventSummary toSummary(Event event, int bookedSeats) {
		return new EventSummary(event.getId(), event.getTitle(), event.getCategory(), event.getVenue(),
				event.getCity(), event.getStartsAt(), event.getPrice(), event.getImageUrl(), event.getDescription(),
				event.getCapacity(), bookedSeats, Math.max(0, event.getCapacity() - bookedSeats),
				event.isFeatured());
	}

	private PaymentResult toPaymentResult(Booking booking) {
		return new PaymentResult(booking.getId(), booking.getEvent().getTitle(),
				bookedSeatRepository.findSeatLabelsByBookingId(booking.getId()), booking.getTotalAmount(),
				booking.getStatus(), booking.getPaymentReference(), booking.getHoldExpiresAt());
	}

	private BookingView toBookingView(Booking booking, LocalDateTime now) {
		BookingStatus status = booking.getStatus();
		if ((status == BookingStatus.RESERVED || status == BookingStatus.PAYMENT_FAILED)
				&& booking.getHoldExpiresAt() != null && !booking.getHoldExpiresAt().isAfter(now)) {
			status = BookingStatus.EXPIRED;
		}
		Event event = booking.getEvent();
		return new BookingView(booking.getId(), event.getTitle(), event.getCategory(), event.getVenue(),
				event.getCity(), event.getStartsAt(), event.getImageUrl(),
				bookedSeatRepository.findSeatLabelsByBookingId(booking.getId()), booking.getTotalAmount(),
				status, booking.getCreatedAt(), booking.getHoldExpiresAt(), booking.getPaymentReference());
	}

	public record EventSummary(Long id, String title, String category, String venue, String city,
			java.time.LocalDateTime startsAt, BigDecimal price, String imageUrl, String description,
			int capacity, int bookedSeats, int availableSeats, boolean featured) {
	}

	public record EventDetails(EventSummary event, List<String> bookedSeats) {
	}

	public record SeatHold(Long bookingId, String eventTitle, List<String> seats, BigDecimal totalAmount,
			String customerName, String customerEmail, LocalDateTime holdExpiresAt, BookingStatus status) {
	}

	public record PaymentResult(Long bookingId, String eventTitle, List<String> seats, BigDecimal totalAmount,
			BookingStatus status, String paymentReference, LocalDateTime holdExpiresAt) {
	}

	public record BookingView(Long bookingId, String eventTitle, String category, String venue, String city,
			java.time.LocalDateTime startsAt, String imageUrl, List<String> seats, BigDecimal totalAmount,
			BookingStatus status, LocalDateTime createdAt, LocalDateTime holdExpiresAt, String paymentReference) {
	}
}
