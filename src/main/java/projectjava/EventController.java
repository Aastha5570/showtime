package projectjava;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class EventController {
	private final EventBookingService eventBookingService;

	public EventController(EventBookingService eventBookingService) {
		this.eventBookingService = eventBookingService;
	}

	@GetMapping("/events")
	public List<EventBookingService.EventSummary> getEvents() {
		return eventBookingService.getEvents();
	}

	@GetMapping("/events/{eventId}")
	public EventBookingService.EventDetails getEvent(@PathVariable Long eventId) {
		return eventBookingService.getEvent(eventId);
	}

	@PostMapping("/bookings")
	public ResponseEntity<EventBookingService.BookingConfirmation> book(
			@Valid @RequestBody CreateBookingRequest request) {
		EventBookingService.BookingConfirmation confirmation = eventBookingService.book(
				request.eventId(), request.customerName(), request.customerEmail(), request.seats());
		return ResponseEntity.created(URI.create("/api/bookings/" + confirmation.bookingId()))
				.body(confirmation);
	}

	private record CreateBookingRequest(
			@NotNull Long eventId,
			@NotBlank @Size(max = 100) String customerName,
			@NotBlank @Email @Size(max = 254) String customerEmail,
			@NotEmpty @Size(max = 8) List<@Pattern(regexp = "^[A-J](?:[1-9]|1[0-2])$") String> seats) {
	}
}
