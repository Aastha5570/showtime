package com.showtime;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

@Component
public class RazorpayGateway {
	private static final Logger LOGGER = LoggerFactory.getLogger(RazorpayGateway.class);
	private static final String API_BASE_URL = "https://api.razorpay.com/v1";
	private static final String CURRENCY = "INR";
	private static final String HMAC_ALGORITHM = "HmacSHA256";

	private final RestClient restClient = RestClient.builder().baseUrl(API_BASE_URL).build();
	private final RazorpayProperties properties;

	public RazorpayGateway(RazorpayProperties properties) {
		this.properties = properties;
	}

	public GatewayOrder createOrder(long amountPaise, String receipt, Map<String, String> notes) {
		requirePaymentConfiguration();
		try {
			JsonNode response = restClient.post()
					.uri("/orders")
					.headers(headers -> headers.setBasicAuth(properties.getKeyId(), properties.getKeySecret()))
					.body(Map.of("amount", amountPaise, "currency", CURRENCY, "receipt", receipt, "notes", notes))
					.retrieve()
					.body(JsonNode.class);
			if (response == null || response.path("id").asText().isBlank()) {
				throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Razorpay returned an invalid order response");
			}
			return new GatewayOrder(response.path("id").asText(), response.path("amount").asLong(),
					response.path("currency").asText());
		} catch (RestClientException exception) {
			LOGGER.warn("Razorpay order creation failed", exception);
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not create a Razorpay order");
		}
	}

	public GatewayPayment fetchPayment(String paymentId) {
		requirePaymentConfiguration();
		try {
			JsonNode response = restClient.get()
					.uri("/payments/{paymentId}", paymentId)
					.headers(headers -> headers.setBasicAuth(properties.getKeyId(), properties.getKeySecret()))
					.retrieve()
					.body(JsonNode.class);
			if (response == null || response.path("id").asText().isBlank()) {
				throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Razorpay returned an invalid payment response");
			}
			return new GatewayPayment(response.path("id").asText(), response.path("order_id").asText(),
					response.path("status").asText(), response.path("amount").asLong(),
					response.path("currency").asText());
		} catch (RestClientException exception) {
			LOGGER.warn("Razorpay payment lookup failed", exception);
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not verify the Razorpay payment");
		}
	}

	public GatewayPayment capturePayment(String paymentId, long amountPaise) {
		requirePaymentConfiguration();
		try {
			JsonNode response = restClient.post()
					.uri("/payments/{paymentId}/capture", paymentId)
					.headers(headers -> headers.setBasicAuth(properties.getKeyId(), properties.getKeySecret()))
					.body(Map.of("amount", amountPaise, "currency", CURRENCY))
					.retrieve()
					.body(JsonNode.class);
			if (response == null || response.path("id").asText().isBlank()) {
				throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Razorpay returned an invalid capture response");
			}
			return new GatewayPayment(response.path("id").asText(), response.path("order_id").asText(),
					response.path("status").asText(), response.path("amount").asLong(),
					response.path("currency").asText());
		} catch (RestClientException exception) {
			LOGGER.warn("Razorpay payment capture failed", exception);
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not capture the Razorpay payment");
		}
	}

	public String refundPayment(String paymentId, long amountPaise, String bookingId) {
		requirePaymentConfiguration();
		try {
			JsonNode response = restClient.post()
					.uri("/payments/{paymentId}/refund", paymentId)
					.headers(headers -> headers.setBasicAuth(properties.getKeyId(), properties.getKeySecret()))
					.body(Map.of("amount", amountPaise, "notes", Map.of("bookingId", bookingId)))
					.retrieve()
					.body(JsonNode.class);
			if (response == null || response.path("id").asText().isBlank()) {
				throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Razorpay returned an invalid refund response");
			}
			return response.path("id").asText();
		} catch (RestClientException exception) {
			LOGGER.error("Razorpay refund request failed for booking {}", bookingId, exception);
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not refund the captured payment");
		}
	}

	public boolean verifyCheckoutSignature(String orderId, String paymentId, String signature) {
		if (properties.getKeySecret().isBlank()) {
			return false;
		}
		return verifyHmac(orderId + "|" + paymentId, signature, properties.getKeySecret());
	}

	public boolean verifyWebhookSignature(byte[] body, String signature) {
		if (properties.getWebhookSecret().isBlank()) {
			return false;
		}
		return verifyHmac(body, signature, properties.getWebhookSecret());
	}

	public String getKeyId() {
		requirePaymentConfiguration();
		return properties.getKeyId();
	}

	public static boolean verifyHmac(String message, String signature, String secret) {
		if (message == null || signature == null || secret == null || secret.isBlank()) {
			return false;
		}
		return verifyHmac(message.getBytes(StandardCharsets.UTF_8), signature, secret);
	}

	private static boolean verifyHmac(byte[] message, String signature, String secret) {
		if (message == null || signature == null || secret == null || secret.isBlank()) {
			return false;
		}
		try {
			Mac mac = Mac.getInstance(HMAC_ALGORITHM);
			mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
			byte[] expected = HexFormat.of().formatHex(mac.doFinal(message))
					.getBytes(StandardCharsets.US_ASCII);
			byte[] supplied = signature.toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.US_ASCII);
			return MessageDigest.isEqual(expected, supplied);
		} catch (java.security.GeneralSecurityException exception) {
			throw new IllegalStateException("HMAC-SHA256 is unavailable", exception);
		}
	}

	private void requirePaymentConfiguration() {
		if (!properties.isConfigured()) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
					"Razorpay is not configured; set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET");
		}
	}

	public record GatewayOrder(String orderId, long amountPaise, String currency) {
	}

	public record GatewayPayment(String paymentId, String orderId, String status, long amountPaise, String currency) {
	}
}
