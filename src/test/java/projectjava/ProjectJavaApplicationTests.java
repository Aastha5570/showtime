package projectjava;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(classes = ProjectJavaApplication.class)
class ProjectJavaApplicationTests {

	@Autowired
	private AuthService authService;

	@Autowired
	private UserAccountRepository userAccountRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private EventBookingService eventBookingService;

	@Autowired
	private EventRepository eventRepository;

	@Autowired
	private BookingRepository bookingRepository;

	@Autowired
	private BookedSeatRepository bookedSeatRepository;

	@BeforeEach
	void clearAccounts() {
		userAccountRepository.deleteAll();
		bookedSeatRepository.deleteAll();
		bookingRepository.deleteAll();
	}

	@Test
	void contextLoads() {
	}

	@Test
	void signsUpAndAuthenticatesWithHashedPassword() {
		UserAccount account = authService.signUp("  PERSON@example.com ", "correct-horse");

		assertEquals("person@example.com", account.getEmail());
		String storedHash = jdbcTemplate.queryForObject(
				"SELECT password_hash FROM user_accounts WHERE id = ?", String.class, account.getId());
		assertNotEquals("correct-horse", storedHash);
		assertEquals(account.getId(), authService.logIn("person@example.com", "correct-horse").getId());
	}

	@Test
	void rejectsDuplicateEmailsAndInvalidPasswords() {
		authService.signUp("person@example.com", "correct-horse");

		ResponseStatusException duplicate = assertThrows(ResponseStatusException.class,
				() -> authService.signUp("PERSON@example.com", "another-password"));
		ResponseStatusException invalidPassword = assertThrows(ResponseStatusException.class,
				() -> authService.logIn("person@example.com", "wrong-password"));

		assertEquals(HttpStatus.CONFLICT, duplicate.getStatusCode());
		assertEquals(HttpStatus.UNAUTHORIZED, invalidPassword.getStatusCode());
	}

	@Test
	void booksSeatsAndRejectsAnAlreadyBookedSeat() {
		Event event = eventRepository.findAll().getFirst();
		EventBookingService.SeatHold confirmation = eventBookingService.reserveSeats(
				event.getId(), "  Alex Morgan ", " ALEX@EXAMPLE.COM ", List.of("A1", "A2"));

		assertEquals("Alex Morgan", confirmation.customerName());
		assertEquals("alex@example.com", confirmation.customerEmail());
		assertEquals(new BigDecimal("4998.00"), confirmation.totalAmount());
		assertEquals(118, eventBookingService.getEvent(event.getId()).event().availableSeats());

		ResponseStatusException unavailable = assertThrows(ResponseStatusException.class,
				() -> eventBookingService.reserveSeats(event.getId(), "Jamie", "jamie@example.com", List.of("A1")));
		assertEquals(HttpStatus.CONFLICT, unavailable.getStatusCode());
	}

	@Test
	void rejectsDuplicateSeatsInOneBooking() {
		Event event = eventRepository.findAll().getFirst();

		ResponseStatusException duplicateSeat = assertThrows(ResponseStatusException.class,
				() -> eventBookingService.reserveSeats(event.getId(), "Alex", "alex@example.com", List.of("A1", "A1")));

		assertEquals(HttpStatus.BAD_REQUEST, duplicateSeat.getStatusCode());
		assertEquals(0, bookingRepository.count());
	}

	@Test
	void onlyOneConcurrentRequestCanBookTheSameSeat() throws Exception {
		Event event = eventRepository.findAll().getFirst();
		ExecutorService executor = Executors.newFixedThreadPool(2);
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		try {
			Future<Boolean> first = executor.submit(() -> tryBookSameSeat(event.getId(), ready, start));
			Future<Boolean> second = executor.submit(() -> tryBookSameSeat(event.getId(), ready, start));
			assertEquals(true, ready.await(5, TimeUnit.SECONDS));
			start.countDown();

			assertNotEquals(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
			assertEquals(119, eventBookingService.getEvent(event.getId()).event().availableSeats());
		} finally {
			executor.shutdownNow();
		}
	}

	private boolean tryBookSameSeat(Long eventId, CountDownLatch ready, CountDownLatch start) throws Exception {
		ready.countDown();
		start.await();
		try {
			eventBookingService.reserveSeats(eventId, "Concurrent Guest", "guest@example.com", List.of("J12"));
			return true;
		} catch (ResponseStatusException conflict) {
			assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
			return false;
		}
	}

	@Test
	void paymentFailureCanRetryAndSuccessfulPaymentIsIdempotent() {
		Event event = eventRepository.findAll().getFirst();
		EventBookingService.SeatHold hold = eventBookingService.reserveSeats(
				event.getId(), "Alex Morgan", "alex@example.com", List.of("B3"));

		EventBookingService.PaymentResult failed = eventBookingService.processMockPayment(hold.bookingId(), false);
		assertEquals(BookingStatus.PAYMENT_FAILED, failed.status());
		assertEquals(119, eventBookingService.getEvent(event.getId()).event().availableSeats());

		EventBookingService.PaymentResult paid = eventBookingService.processMockPayment(hold.bookingId(), true);
		assertEquals(BookingStatus.CONFIRMED, paid.status());
		assertEquals(List.of("B3"), paid.seats());
		assertEquals(true, paid.paymentReference().startsWith("MOCK-"));

		EventBookingService.PaymentResult repeated = eventBookingService.processMockPayment(hold.bookingId(), false);
		assertEquals(BookingStatus.CONFIRMED, repeated.status());
		assertEquals(paid.paymentReference(), repeated.paymentReference());
		assertEquals(BookingStatus.CONFIRMED,
				eventBookingService.getBookingsForEmail("ALEX@example.com").getFirst().status());
	}

	@Test
	void expiredSeatHoldsAreReleasedForTheNextCustomer() {
		Event event = eventRepository.findAll().getFirst();
		EventBookingService.SeatHold hold = eventBookingService.reserveSeats(
				event.getId(), "Alex Morgan", "alex@example.com", List.of("C4"));
		jdbcTemplate.update("UPDATE bookings SET hold_expires_at = ? WHERE id = ?",
				java.sql.Timestamp.valueOf(LocalDateTime.now().minusMinutes(1)), hold.bookingId());

		assertEquals(120, eventBookingService.getEvent(event.getId()).event().availableSeats());
		EventBookingService.SeatHold nextCustomer = eventBookingService.reserveSeats(
				event.getId(), "Jamie", "jamie@example.com", List.of("C4"));

		assertNotEquals(hold.bookingId(), nextCustomer.bookingId());
		assertEquals(BookingStatus.EXPIRED, bookingRepository.findById(hold.bookingId()).orElseThrow().getStatus());
	}
}

