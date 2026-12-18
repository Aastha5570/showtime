package com.showtime;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

final class BookingToken {
	private static final SecureRandom RANDOM = new SecureRandom();

	private BookingToken() {
	}

	static String create() {
		byte[] token = new byte[32];
		RANDOM.nextBytes(token);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(token);
	}

	static String hash(String token) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
					.digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is unavailable", exception);
		}
	}

	static boolean matches(String token, String expectedHash) {
		if (token == null || token.isBlank() || expectedHash == null) {
			return false;
		}
		return MessageDigest.isEqual(hash(token).getBytes(java.nio.charset.StandardCharsets.US_ASCII),
				expectedHash.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
	}
}
