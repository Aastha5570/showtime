package com.example.projectjava;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.projectjava.auth.AuthService;
import com.example.projectjava.auth.UserAccount;
import com.example.projectjava.auth.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
class ProjectJavaApplicationTests {

	@Autowired
	private AuthService authService;

	@Autowired
	private UserAccountRepository userAccountRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void clearAccounts() {
		userAccountRepository.deleteAll();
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
}
