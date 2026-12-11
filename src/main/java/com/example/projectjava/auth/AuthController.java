package com.example.projectjava.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
	private static final String ACCOUNT_ID_SESSION_KEY = "accountId";

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/signup")
	public ResponseEntity<AuthResponse> signUp(@Valid @RequestBody SignUpRequest request) {
		UserAccount account = authService.signUp(request.email(), request.password());
		return ResponseEntity.status(HttpStatus.CREATED).body(new AuthResponse(account.getEmail()));
	}

	@PostMapping("/login")
	public AuthResponse logIn(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
		UserAccount account = authService.logIn(request.email(), request.password());
		HttpSession previousSession = httpRequest.getSession(false);
		if (previousSession != null) {
			previousSession.invalidate();
		}
		httpRequest.getSession(true).setAttribute(ACCOUNT_ID_SESSION_KEY, account.getId());
		return new AuthResponse(account.getEmail());
	}

	@GetMapping("/me")
	public AuthResponse currentAccount(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null || !(session.getAttribute(ACCOUNT_ID_SESSION_KEY) instanceof Long accountId)) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not logged in");
		}
		return new AuthResponse(authService.getAccount(accountId).getEmail());
	}

	@PostMapping("/logout")
	public ResponseEntity<Void> logOut(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		return ResponseEntity.noContent().build();
	}

	private record SignUpRequest(
			@NotBlank @Email @Size(max = 254) String email,
			@NotBlank @Size(min = 8, max = 72) String password) {
	}

	private record LoginRequest(
			@NotBlank @Email @Size(max = 254) String email,
			@NotBlank @Size(max = 72) String password) {
	}

	private record AuthResponse(String email) {
	}
}
