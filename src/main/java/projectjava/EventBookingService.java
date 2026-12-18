package projectjava;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EventBookingService {
	private static final int MAX_SEATS_PER_BOOKING = 8;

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
		return eventRepository.findAll().stream()
				.map(event -> toSummary(event, Math.toIntExact(bookedSeatRepository.countByEventId(event.getId()))))
				.toList();
	}

	@Transactional(readOnly = true)
	public EventDetails getEvent(Long eventId) {
		Event event = findEvent(eventId);
		List<String> bookedSeats = bookedSeatRepository.findAllByEventId(eventId).stream()
				.map(BookedSeat::getSeatLabel)
				.sorted()
				.toList();
		return new EventDetails(toSummary(event, bookedSeats.size()), bookedSeats);
	}

	@Transactional
	public BookingConfirmation book(Long eventId, String customerName, String customerEmail, List<String> seats) {
		if (seats.size() > MAX_SEATS_PER_BOOKING) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"A booking can contain at most " + MAX_SEATS_PER_BOOKING + " seats");
		}
		if (seats.stream().distinct().count() != seats.size()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The same seat cannot be selected more than once");
		}

		Event event = eventRepository.findByIdForUpdate(eventId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
		Set<String> alreadyBooked = bookedSeatRepository.findAllByEventId(eventId).stream()
				.map(BookedSeat::getSeatLabel)
				.collect(Collectors.toSet());
		List<String> unavailable = seats.stream().filter(alreadyBooked::contains).toList();
		if (!unavailable.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"These seats are no longer available: " + String.join(", ", unavailable));
		}
		if (alreadyBooked.size() + seats.size() > event.getCapacity()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "There are not enough seats remaining");
		}

		BigDecimal totalAmount = event.getPrice().multiply(BigDecimal.valueOf(seats.size()));
		Booking booking = bookingRepository.saveAndFlush(
				new Booking(event, customerName.trim(), customerEmail.trim().toLowerCase(Locale.ROOT), totalAmount));
		bookedSeatRepository.saveAll(seats.stream().map(seat -> new BookedSeat(event, booking, seat)).toList());
		return new BookingConfirmation(booking.getId(), event.getTitle(), seats, totalAmount,
				booking.getCustomerName(), booking.getCustomerEmail());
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

	public record EventSummary(Long id, String title, String category, String venue, String city,
			java.time.LocalDateTime startsAt, BigDecimal price, String imageUrl, String description,
			int capacity, int bookedSeats, int availableSeats, boolean featured) {
	}

	public record EventDetails(EventSummary event, List<String> bookedSeats) {
	}

	public record BookingConfirmation(Long bookingId, String eventTitle, List<String> seats, BigDecimal totalAmount,
			String customerName, String customerEmail) {
	}
}
