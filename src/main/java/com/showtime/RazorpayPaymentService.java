package com.showtime;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class RazorpayPaymentService {
	private static final String CURRENCY = "INR";

	private final BookingPaymentStateService bookingPaymentStateService;
	private final RazorpayGateway razorpayGateway;
	private final ObjectMapper objectMapper;

	public RazorpayPaymentService(BookingPaymentStateService bookingPaymentStateService,
			RazorpayGateway razorpayGateway, ObjectMapper objectMapper) {
		this.bookingPaymentStateService = bookingPaymentStateService;
		this.razorpayGateway = razorpayGateway;
		this.objectMapper = objectMapper;
	}

	public PaymentOrder createOrder(Long bookingId) {
		BookingPaymentStateService.PaymentState state = bookingPaymentStateService.getPaymentState(bookingId);
		if (state.status() == BookingStatus.EXPIRED) {
			return toPaymentOrder(state, null);
		}
		if (state.status() == BookingStatus.CONFIRMED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This booking is already paid");
		}
		if (state.status() == BookingStatus.REFUND_PENDING
				|| state.status() == BookingStatus.REFUND_PROCESSING || state.status() == BookingStatus.REFUNDED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This booking is not payable");
		}
		if (state.gatewayOrderId() != null) {
			return toPaymentOrder(state, razorpayGateway.getKeyId());
		}

		long amountPaise = toPaise(state.totalAmount());
		RazorpayGateway.GatewayOrder gatewayOrder = razorpayGateway.createOrder(amountPaise,
				"booking-" + bookingId, Map.of("bookingId", bookingId.toString()));
		if (!CURRENCY.equals(gatewayOrder.currency()) || amountPaise != gatewayOrder.amountPaise()) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Razorpay order amount did not match the booking");
		}
		BookingPaymentStateService.PaymentState saved =
				bookingPaymentStateService.attachOrder(bookingId, gatewayOrder.orderId());
		if (saved.status() == BookingStatus.EXPIRED) {
			return toPaymentOrder(saved, null);
		}
		return toPaymentOrder(saved, razorpayGateway.getKeyId());
	}

	public PaymentReceipt confirmCheckout(Long bookingId, CheckoutConfirmation confirmation) {
		BookingPaymentStateService.PaymentState state = bookingPaymentStateService.getPaymentState(bookingId);
		if (state.status() == BookingStatus.CONFIRMED) {
			if (!confirmation.paymentId().equals(state.paymentReference())) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "This booking has already been paid");
			}
			return toReceipt(state);
		}
		if (state.status() == BookingStatus.REFUNDED || state.status() == BookingStatus.REFUND_PROCESSING) {
			if (!confirmation.paymentId().equals(state.paymentReference())) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "This booking has already been paid");
			}
			return toReceipt(state);
		}
		if (state.status() == BookingStatus.REFUND_PENDING) {
			if (!confirmation.paymentId().equals(state.paymentReference())) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment does not match this booking");
			}
			return toReceipt(refundIfNeeded(bookingId, confirmation.paymentId(), state));
		}
		if (state.gatewayOrderId() == null || !state.gatewayOrderId().equals(confirmation.orderId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment order does not match this booking");
		}
		verifySignature(confirmation.orderId(), confirmation.paymentId(), confirmation.signature());
		RazorpayGateway.GatewayPayment payment = razorpayGateway.fetchPayment(confirmation.paymentId());
		verifyPaymentDetails(payment, state, confirmation.orderId());
		if ("authorized".equals(payment.status())) {
			payment = razorpayGateway.capturePayment(payment.paymentId(), toPaise(state.totalAmount()));
			verifyPaymentDetails(payment, state, confirmation.orderId());
		}
		if (!"captured".equals(payment.status())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Razorpay has not captured this payment");
		}

		BookingPaymentStateService.PaymentState result = bookingPaymentStateService.recordCapturedPayment(
				bookingId, confirmation.orderId(), confirmation.paymentId());
		if (result.status() == BookingStatus.REFUND_PENDING) {
			result = refundIfNeeded(bookingId, confirmation.paymentId(), result);
		}
		return toReceipt(result);
	}

	public void handleWebhook(byte[] body, String signature) {
		if (!razorpayGateway.verifyWebhookSignature(body, signature)) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Razorpay webhook signature");
		}
		JsonNode payload;
		try {
			payload = objectMapper.readTree(body);
		} catch (JacksonException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Razorpay webhook payload");
		}
		String eventType = payload.path("event").asText();
		JsonNode payment = payload.path("payload").path("payment").path("entity");
		if (!"payment.captured".equals(eventType) && !"payment.failed".equals(eventType)) {
			return;
		}
		String paymentId = payment.path("id").asText();
		String orderId = payment.path("order_id").asText();
		Long bookingId;
		try {
			bookingId = Long.parseLong(payment.path("notes").path("bookingId").asText());
		} catch (NumberFormatException exception) {
			bookingId = bookingPaymentStateService.getBookingIdForOrder(orderId);
		}
		BookingPaymentStateService.PaymentState state = bookingPaymentStateService.getPaymentState(bookingId);
		if (!orderId.equals(state.gatewayOrderId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Webhook order does not match this booking");
		}
		if ("payment.failed".equals(eventType)) {
			bookingPaymentStateService.markPaymentFailed(bookingId, orderId);
			return;
		}
		if (payment.path("amount").asLong() != toPaise(state.totalAmount())
				|| !CURRENCY.equals(payment.path("currency").asText())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Webhook payment amount does not match the booking");
		}
		BookingPaymentStateService.PaymentState result =
				bookingPaymentStateService.recordCapturedPayment(bookingId, orderId, paymentId);
		if (result.status() == BookingStatus.REFUND_PENDING) {
			refundIfNeeded(bookingId, paymentId, result);
		}
	}

	private BookingPaymentStateService.PaymentState refundIfNeeded(Long bookingId, String paymentId,
			BookingPaymentStateService.PaymentState state) {
		BookingPaymentStateService.RefundClaim claim = bookingPaymentStateService.claimRefund(bookingId, paymentId);
		if (!claim.claimed()) {
			return claim.state();
		}
		try {
			String refundId = razorpayGateway.refundPayment(paymentId, toPaise(state.totalAmount()),
					bookingId.toString());
			return bookingPaymentStateService.completeRefund(bookingId, paymentId, refundId);
		} catch (ResponseStatusException exception) {
			return claim.state();
		}
	}

	private void verifySignature(String orderId, String paymentId, String signature) {
		if (!razorpayGateway.verifyCheckoutSignature(orderId, paymentId, signature)) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Razorpay payment signature");
		}
	}

	private void verifyPaymentDetails(RazorpayGateway.GatewayPayment payment,
			BookingPaymentStateService.PaymentState state, String orderId) {
		if (!orderId.equals(payment.orderId()) || toPaise(state.totalAmount()) != payment.amountPaise()
				|| !CURRENCY.equals(payment.currency())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Razorpay payment details do not match the booking");
		}
	}

	private long toPaise(BigDecimal amount) {
		return amount.movePointRight(2).longValueExact();
	}

	private PaymentOrder toPaymentOrder(BookingPaymentStateService.PaymentState state, String keyId) {
		return new PaymentOrder(state.bookingId(), state.eventTitle(), state.seats(), state.totalAmount(),
				toPaise(state.totalAmount()), CURRENCY, keyId, state.gatewayOrderId(), state.status(),
				state.holdExpiresAt());
	}

	private PaymentReceipt toReceipt(BookingPaymentStateService.PaymentState state) {
		return new PaymentReceipt(state.bookingId(), state.eventTitle(), state.startsAt(), state.venue(),
				state.customerName(), state.customerEmail(), state.seats(), state.totalAmount(),
				state.status(), state.paymentReference());
	}

	public record PaymentOrder(Long bookingId, String eventTitle, java.util.List<String> seats,
			BigDecimal totalAmount, long amountPaise, String currency, String keyId, String orderId,
			BookingStatus status, java.time.LocalDateTime holdExpiresAt) {
	}

	public record CheckoutConfirmation(
			@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 80) String paymentId,
			@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 80) String orderId,
			@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 128) String signature) {
	}

	public record PaymentReceipt(Long bookingId, String eventTitle, java.time.LocalDateTime startsAt,
			String venue, String customerName, String customerEmail, java.util.List<String> seats,
			BigDecimal totalAmount, BookingStatus status, String paymentReference) {
	}
}
