package com.showtime;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BookingPaymentStateService {
	private final BookingRepository bookingRepository;
	private final EventRepository eventRepository;
	private final BookedSeatRepository bookedSeatRepository;

	public BookingPaymentStateService(BookingRepository bookingRepository, EventRepository eventRepository,
			BookedSeatRepository bookedSeatRepository) {
		this.bookingRepository = bookingRepository;
		this.eventRepository = eventRepository;
		this.bookedSeatRepository = bookedSeatRepository;
	}

	@Transactional
	public PaymentState getPaymentState(Long bookingId) {
		Booking booking = lockBooking(bookingId);
		expireIfNecessary(booking);
		return toState(booking);
	}

	@Transactional(readOnly = true)
	public Long getBookingIdForOrder(String orderId) {
		return bookingRepository.findByGatewayOrderId(orderId)
				.map(Booking::getId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found for order"));
	}

	@Transactional
	public PaymentState attachOrder(Long bookingId, String orderId) {
		Booking booking = lockBooking(bookingId);
		expireIfNecessary(booking);
		if (booking.getGatewayOrderId() == null && canPay(booking.getStatus())) {
			booking.setGatewayOrderId(orderId);
		}
		return toState(booking);
	}

	@Transactional
	public PaymentState recordCapturedPayment(Long bookingId, String orderId, String paymentId) {
		Booking booking = lockBooking(bookingId);
		LocalDateTime now = LocalDateTime.now();
		expireIfNecessary(booking);
		if (booking.getStatus() == BookingStatus.CONFIRMED) {
			if (!paymentId.equals(booking.getPaymentReference())) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "This booking has already been paid");
			}
			return toState(booking);
		}
		if (booking.getStatus() == BookingStatus.REFUNDED
				|| booking.getStatus() == BookingStatus.REFUND_PENDING
				|| booking.getStatus() == BookingStatus.REFUND_PROCESSING) {
			return toState(booking);
		}
		if (!orderId.equals(booking.getGatewayOrderId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment order does not match this booking");
		}
		if (booking.getStatus() == BookingStatus.EXPIRED
				|| booking.getHoldExpiresAt() == null || !booking.getHoldExpiresAt().isAfter(now)) {
			bookedSeatRepository.deleteAllForBooking(bookingId);
			booking.markRefundPending(paymentId, now);
		} else {
			booking.confirmPayment(paymentId, now);
		}
		return toState(booking);
	}

	@Transactional
	public PaymentState markPaymentFailed(Long bookingId, String orderId) {
		Booking booking = lockBooking(bookingId);
		expireIfNecessary(booking);
		if (orderId.equals(booking.getGatewayOrderId()) && canPay(booking.getStatus())) {
			booking.markPaymentFailed();
		}
		return toState(booking);
	}

	@Transactional
	public RefundClaim claimRefund(Long bookingId, String paymentId) {
		Booking booking = lockBooking(bookingId);
		if (booking.getStatus() == BookingStatus.REFUND_PENDING
				&& paymentId.equals(booking.getPaymentReference())) {
			booking.markRefundProcessing();
			return new RefundClaim(true, toState(booking));
		}
		return new RefundClaim(false, toState(booking));
	}

	@Transactional
	public PaymentState completeRefund(Long bookingId, String paymentId, String refundId) {
		Booking booking = lockBooking(bookingId);
		if (booking.getStatus() == BookingStatus.REFUND_PROCESSING
				&& paymentId.equals(booking.getPaymentReference())) {
			booking.markRefunded(refundId);
		}
		return toState(booking);
	}

	private Booking lockBooking(Long bookingId) {
		Booking firstRead = bookingRepository.findById(bookingId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
		eventRepository.findByIdForUpdate(firstRead.getEvent().getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
		return bookingRepository.findByIdForUpdate(bookingId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
	}

	private void expireIfNecessary(Booking booking) {
		BookingStatus status = booking.getStatus();
		if (canPay(status) && (booking.getHoldExpiresAt() == null
				|| !booking.getHoldExpiresAt().isAfter(LocalDateTime.now()))) {
			booking.expire();
			bookedSeatRepository.deleteAllForBooking(booking.getId());
		}
	}

	private boolean canPay(BookingStatus status) {
		return status == BookingStatus.RESERVED || status == BookingStatus.PAYMENT_FAILED;
	}

	private PaymentState toState(Booking booking) {
		Event event = booking.getEvent();
		return new PaymentState(booking.getId(), event.getTitle(), event.getStartsAt(), event.getVenue(),
				booking.getCustomerName(), booking.getCustomerEmail(),
				bookedSeatRepository.findSeatLabelsByBookingId(booking.getId()), booking.getTotalAmount(),
				booking.getGatewayOrderId(), booking.getPaymentReference(), booking.getStatus(),
				booking.getHoldExpiresAt());
	}

	public record PaymentState(Long bookingId, String eventTitle, LocalDateTime startsAt, String venue,
			String customerName, String customerEmail, List<String> seats, BigDecimal totalAmount,
			String gatewayOrderId, String paymentReference, BookingStatus status, LocalDateTime holdExpiresAt) {
	}

	public record RefundClaim(boolean claimed, PaymentState state) {
	}
}
