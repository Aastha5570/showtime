package com.showtime;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "bookings")
public class Booking {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "event_id", nullable = false)
	private Event event;

	@Column(name = "customer_name", nullable = false, length = 100)
	private String customerName;

	@Column(name = "customer_email", nullable = false, length = 254)
	private String customerEmail;

	@Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
	private BigDecimal totalAmount;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	@Column(name = "hold_expires_at")
	private LocalDateTime holdExpiresAt;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "varchar(24) default 'CONFIRMED'")
	private BookingStatus status = BookingStatus.CONFIRMED;

	@Column(name = "payment_reference", length = 80)
	private String paymentReference;

	@Column(name = "gateway_order_id", length = 80)
	private String gatewayOrderId;

	@Column(name = "paid_at")
	private LocalDateTime paidAt;

	@Column(name = "refund_reference", length = 80)
	private String refundReference;

	@Column(name = "reservation_token_hash", length = 64)
	private String reservationTokenHash;

	protected Booking() {
	}

	public Booking(Event event, String customerName, String customerEmail, BigDecimal totalAmount,
			LocalDateTime holdExpiresAt, String reservationTokenHash) {
		this.event = event;
		this.customerName = customerName;
		this.customerEmail = customerEmail;
		this.totalAmount = totalAmount;
		this.createdAt = LocalDateTime.now();
		this.holdExpiresAt = holdExpiresAt;
		this.status = BookingStatus.RESERVED;
		this.reservationTokenHash = reservationTokenHash;
	}

	public void confirmPayment(String paymentReference, LocalDateTime paidAt) {
		this.status = BookingStatus.CONFIRMED;
		this.paymentReference = paymentReference;
		this.paidAt = paidAt;
	}

	public void markRefundPending(String paymentReference, LocalDateTime paidAt) {
		this.status = BookingStatus.REFUND_PENDING;
		this.paymentReference = paymentReference;
		this.paidAt = paidAt;
	}

	public void markRefunded(String refundReference) {
		this.status = BookingStatus.REFUNDED;
		this.refundReference = refundReference;
	}

	public void markRefundProcessing() {
		this.status = BookingStatus.REFUND_PROCESSING;
	}

	public void setGatewayOrderId(String gatewayOrderId) {
		this.gatewayOrderId = gatewayOrderId;
	}

	public void markPaymentFailed() {
		this.status = BookingStatus.PAYMENT_FAILED;
	}

	public void expire() {
		this.status = BookingStatus.EXPIRED;
	}

	public Long getId() {
		return id;
	}

	public Event getEvent() {
		return event;
	}

	public String getCustomerName() {
		return customerName;
	}

	public String getCustomerEmail() {
		return customerEmail;
	}

	public BigDecimal getTotalAmount() {
		return totalAmount;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public LocalDateTime getHoldExpiresAt() {
		return holdExpiresAt;
	}

	public BookingStatus getStatus() {
		return status;
	}

	public String getPaymentReference() {
		return paymentReference;
	}

	public String getGatewayOrderId() {
		return gatewayOrderId;
	}

	public LocalDateTime getPaidAt() {
		return paidAt;
	}

	public String getRefundReference() {
		return refundReference;
	}

	public boolean hasReservationToken(String token) {
		return BookingToken.matches(token, reservationTokenHash);
	}
}
