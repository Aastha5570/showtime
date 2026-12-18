package com.showtime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RazorpayProperties {
	private final String keyId;
	private final String keySecret;
	private final String webhookSecret;

	public RazorpayProperties(
			@Value("${razorpay.key-id:}") String keyId,
			@Value("${razorpay.key-secret:}") String keySecret,
			@Value("${razorpay.webhook-secret:}") String webhookSecret) {
		this.keyId = keyId;
		this.keySecret = keySecret;
		this.webhookSecret = webhookSecret;
	}

	public String getKeyId() {
		return keyId;
	}

	public String getKeySecret() {
		return keySecret;
	}

	public String getWebhookSecret() {
		return webhookSecret;
	}

	public boolean isConfigured() {
		return !keyId.isBlank() && !keySecret.isBlank();
	}
}
