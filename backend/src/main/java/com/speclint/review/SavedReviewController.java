package com.speclint.review;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Every operation needs the ID of the account that the page displays. */
@RestController
class SavedReviewController {

	static final String DISPLAYED_ACCOUNT = "X-Displayed-Account";

	private final SavedReviewService reviews;

	SavedReviewController(SavedReviewService reviews) {
		this.reviews = reviews;
	}

	@PostMapping("/api/reviews/{id}/save")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void retrySave(@AuthenticationPrincipal OidcUser user,
			@RequestHeader(name = DISPLAYED_ACCOUNT, required = false) String displayedAccount,
			@PathVariable String id) {
		this.reviews.retrySave(user.getSubject(), displayedAccount, id);
	}

}
