package com.showtime;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments/razorpay")
public class RazorpayWebhookController {
	private final RazorpayPaymentService razorpayPaymentService;

	public RazorpayWebhookController(RazorpayPaymentService razorpayPaymentService) {
		this.razorpayPaymentService = razorpayPaymentService;
	}

	@PostMapping("/webhook")
	public ResponseEntity<Void> webhook(@RequestBody byte[] body,
			@RequestHeader(name = "X-Razorpay-Signature", required = false) String signature) {
		razorpayPaymentService.handleWebhook(body, signature);
		return ResponseEntity.noContent().build();
	}
}
