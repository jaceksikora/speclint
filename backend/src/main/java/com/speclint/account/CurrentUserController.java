package com.speclint.account;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CurrentUserController {

	private final AccountService accounts;

	CurrentUserController(AccountService accounts) {
		this.accounts = accounts;
	}

	/**
	 * The page sends the account ID back with each review. The email comes from the session; it is
	 * never stored in the database.
	 */
	record CurrentUserResponse(long accountId, String email) {
	}

	@GetMapping("/api/me")
	CurrentUserResponse currentUser(@AuthenticationPrincipal OidcUser user, CsrfToken csrfToken) {
		// Reading the token sends the XSRF-TOKEN cookie, which the browser needs for later changes.
		csrfToken.getToken();
		return new CurrentUserResponse(accounts.findOrCreate(user.getSubject()), user.getEmail());
	}

}
