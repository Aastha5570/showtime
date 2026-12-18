package projectjava;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.time.LocalDateTime;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(classes = ProjectJavaApplication.class)
@AutoConfigureMockMvc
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

	@Autowired
	private RazorpayPaymentService razorpayPaymentService;

	@Autowired
	private BookingPaymentStateService bookingPaymentStateService;

	@Autowired
	private CinemaRepository cinemaRepository;

	@Autowired
	private MockMvc mockMvc;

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
	void checkoutRequiresRazorpayCredentialsInsteadOfFallingBackToFakePayment() {
		Event event = eventRepository.findAll().getFirst();
		EventBookingService.SeatHold hold = eventBookingService.reserveSeats(
				event.getId(), "Alex Morgan", "alex@example.com", List.of("B3"));

		ResponseStatusException unconfigured = assertThrows(ResponseStatusException.class,
				() -> razorpayPaymentService.createOrder(hold.bookingId()));

		assertEquals(HttpStatus.SERVICE_UNAVAILABLE, unconfigured.getStatusCode());
		assertEquals(119, eventBookingService.getEvent(event.getId()).event().availableSeats());
	}

	@Test
	void verifiesRazorpayCheckoutSignaturesWithHmacSha256() throws Exception {
		String message = "order_test_123|pay_test_456";
		String secret = "local-test-secret";
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
		String signature = HexFormat.of().formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));

		assertEquals(true, RazorpayGateway.verifyHmac(message, signature, secret));
		assertEquals(false, RazorpayGateway.verifyHmac(message, signature + "0", secret));
	}

	@Test
	void movieListingsAreGroupedByCinema() {
		List<EventBookingService.EventSummary> movies = eventBookingService.getEvents().stream()
				.filter(event -> "Movies".equals(event.category()))
				.toList();

		assertEquals(5, cinemaRepository.count());
		assertTrue(movies.size() >= 15);
		assertTrue(movies.stream().allMatch(event -> event.cinemaId() != null && event.cinemaName() != null));
	}

	@Test
	void paymentOrdersRequireTheReservationToken() throws Exception {
		Event event = eventRepository.findAll().getFirst();
		EventBookingService.SeatHold hold = eventBookingService.reserveSeats(
				event.getId(), "Alex Morgan", "alex@example.com", List.of("D4"));

		mockMvc.perform(post("/api/bookings/{bookingId}/payment-order", hold.bookingId()))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/bookings/{bookingId}/payment-order", hold.bookingId())
				.header("X-Booking-Token", hold.reservationToken()))
				.andExpect(status().isServiceUnavailable());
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

	@Test
	void lateCapturedPaymentIsRefundedInsteadOfConfirmingReleasedSeats() {
		Event event = eventRepository.findAll().getFirst();
		EventBookingService.SeatHold hold = eventBookingService.reserveSeats(
				event.getId(), "Alex Morgan", "alex@example.com", List.of("E5"));
		bookingPaymentStateService.attachOrder(hold.bookingId(), "order_test_123");
		jdbcTemplate.update("UPDATE bookings SET hold_expires_at = ? WHERE id = ?",
				java.sql.Timestamp.valueOf(LocalDateTime.now().minusMinutes(1)), hold.bookingId());

		BookingPaymentStateService.PaymentState captured = bookingPaymentStateService.recordCapturedPayment(
				hold.bookingId(), "order_test_123", "pay_test_456");
		BookingPaymentStateService.RefundClaim firstClaim =
				bookingPaymentStateService.claimRefund(hold.bookingId(), "pay_test_456");
		BookingPaymentStateService.RefundClaim duplicateClaim =
				bookingPaymentStateService.claimRefund(hold.bookingId(), "pay_test_456");

		assertEquals(BookingStatus.REFUND_PENDING, captured.status());
		assertEquals(BookingStatus.REFUND_PROCESSING, firstClaim.state().status());
		assertTrue(firstClaim.claimed());
		assertFalse(duplicateClaim.claimed());
		assertEquals(BookingStatus.REFUNDED,
				bookingPaymentStateService.completeRefund(hold.bookingId(), "pay_test_456", "rfnd_test_789").status());
		assertEquals(120, eventBookingService.getEvent(event.getId()).event().availableSeats());
	}
}

