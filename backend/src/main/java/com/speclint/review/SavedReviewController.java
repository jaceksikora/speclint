package com.speclint.review;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The user's own saved reviews. Every operation needs the ID of the account that the page displays. The
 * header is optional here only so that a missing one gets the same answer as a wrong one.
 */
@RestController
@RequestMapping("/api/reviews")
class SavedReviewController {

	static final String DISPLAYED_ACCOUNT = "X-Displayed-Account";

	private final SavedReviewService reviews;

	SavedReviewController(SavedReviewService reviews) {
		this.reviews = reviews;
	}

	record ReviewListItem(UUID id, String identifier, Instant createdAt, int score, ReviewStatus status) {
	}

	record SavedReviewResponse(UUID id, String identifier, Instant createdAt, int score, ReviewStatus status,
			ResultResponse result) {
	}

	/** Text, because Spring would also accept a number as a status. */
	record StatusRequest(String status) {
	}

	record StatusResponse(ReviewStatus status) {
	}

	@GetMapping
	List<ReviewListItem> list(@AuthenticationPrincipal OidcUser user,
			@RequestHeader(name = DISPLAYED_ACCOUNT, required = false) String displayedAccount) {
		return this.reviews.list(user.getSubject(), displayedAccount)
			.stream()
			.map(review -> new ReviewListItem(review.id(), identifier(review.id()), review.createdAt(), review.score(),
					review.status()))
			.toList();
	}

	@GetMapping("/{id}")
	SavedReviewResponse open(@AuthenticationPrincipal OidcUser user,
			@RequestHeader(name = DISPLAYED_ACCOUNT, required = false) String displayedAccount,
			@PathVariable String id) {
		SavedReview review = this.reviews.open(user.getSubject(), displayedAccount, id);
		return new SavedReviewResponse(review.id(), identifier(review.id()), review.createdAt(), review.score(),
				review.status(), ResultResponse.of(review));
	}

	@PatchMapping("/{id}")
	StatusResponse changeStatus(@AuthenticationPrincipal OidcUser user,
			@RequestHeader(name = DISPLAYED_ACCOUNT, required = false) String displayedAccount,
			@PathVariable String id, @RequestBody StatusRequest request) {
		return new StatusResponse(
				this.reviews.changeStatus(user.getSubject(), displayedAccount, id, request.status()));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal OidcUser user,
			@RequestHeader(name = DISPLAYED_ACCOUNT, required = false) String displayedAccount,
			@PathVariable String id) {
		this.reviews.delete(user.getSubject(), displayedAccount, id);
	}

	@PostMapping("/{id}/save")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void retrySave(@AuthenticationPrincipal OidcUser user,
			@RequestHeader(name = DISPLAYED_ACCOUNT, required = false) String displayedAccount,
			@PathVariable String id) {
		this.reviews.retrySave(user.getSubject(), displayedAccount, id);
	}

	/** A neutral name that says nothing about the story, such as Review 7F3A2C1B. */
	private static String identifier(UUID id) {
		return "Review " + id.toString().substring(0, 8).toUpperCase(Locale.ROOT);
	}

}
