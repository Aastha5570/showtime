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
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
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
	private final AuthService authService;

	public EventController(EventBookingService eventBookingService, AuthService authService) {
		this.eventBookingService = eventBookingService;
		this.authService = authService;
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
	public ResponseEntity<EventBookingService.SeatHold> book(
			@Valid @RequestBody CreateBookingRequest request) {
		EventBookingService.SeatHold hold = eventBookingService.reserveSeats(
				request.eventId(), request.customerName(), request.customerEmail(), request.seats());
		return ResponseEntity.created(URI.create("/api/bookings/" + hold.bookingId())).body(hold);
	}

	@PostMapping("/bookings/{bookingId}/mock-payment")
	public EventBookingService.PaymentResult mockPayment(@PathVariable Long bookingId,
			@Valid @RequestBody MockPaymentRequest request) {
		return eventBookingService.processMockPayment(bookingId, request.simulateSuccess());
	}

	@GetMapping("/bookings/mine")
	public List<EventBookingService.BookingView> myBookings(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null || !(session.getAttribute(AuthController.ACCOUNT_ID_SESSION_KEY) instanceof Long accountId)) {
			throw new org.springframework.web.server.ResponseStatusException(
					org.springframework.http.HttpStatus.UNAUTHORIZED, "Sign in to view your bookings");
		}
		return eventBookingService.getBookingsForEmail(authService.getAccount(accountId).getEmail());
	}

	private record CreateBookingRequest(
			@NotNull Long eventId,
			@NotBlank @Size(max = 100) String customerName,
			@NotBlank @Email @Size(max = 254) String customerEmail,
			@NotEmpty @Size(max = 8) List<@Pattern(regexp = "^[A-J](?:[1-9]|1[0-2])$") String> seats) {
	}

	private record MockPaymentRequest(@NotNull Boolean simulateSuccess) {
	}
}
