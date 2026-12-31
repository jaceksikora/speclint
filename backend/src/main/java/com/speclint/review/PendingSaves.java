package com.speclint.review;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.event.LogoutSuccessEvent;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

/**
 * Results that passed the privacy check but couldn't be written to the database. They are kept in memory
 * only, one for each Google subject, so that signing out can remove them without a database call.
 */
@Component
class PendingSaves {

	static final int MAX_RESULTS = 20;

	static final Duration USABLE_FOR = Duration.ofMinutes(30);

	private final Clock clock;

	/** Oldest first. */
	private final Map<String, PendingSave> results = new LinkedHashMap<>();

	PendingSaves(Clock clock) {
		this.clock = clock;
	}

	private record PendingSave(ReviewDraft draft, Instant expiresAt) {
	}

	/** Replaces the user's previous result. */
	synchronized void add(String googleSubject, ReviewDraft draft) {
		this.results.remove(googleSubject);
		if (this.results.size() >= MAX_RESULTS) {
			Iterator<String> oldest = this.results.keySet().iterator();
			oldest.next();
			oldest.remove();
		}
		this.results.put(googleSubject, new PendingSave(draft, this.clock.instant().plus(USABLE_FOR)));
	}

	synchronized Optional<ReviewDraft> find(String googleSubject, UUID reviewId) {
		return Optional.ofNullable(this.results.get(googleSubject))
			.filter(pending -> this.clock.instant().isBefore(pending.expiresAt()))
			.map(PendingSave::draft)
			.filter(draft -> draft.reviewId().equals(reviewId));
	}

	/** Does nothing if a newer result has replaced this one. */
	synchronized void remove(String googleSubject, UUID reviewId) {
		this.results.computeIfPresent(googleSubject,
				(subject, pending) -> pending.draft().reviewId().equals(reviewId) ? null : pending);
	}

	@Scheduled(fixedRate = 60_000)
	synchronized void removeExpired() {
		Instant now = this.clock.instant();
		this.results.values().removeIf(pending -> !now.isBefore(pending.expiresAt()));
	}

	@EventListener
	synchronized void removeOnSignOut(LogoutSuccessEvent event) {
		if (event.getAuthentication().getPrincipal() instanceof OidcUser user) {
			this.results.remove(user.getSubject());
		}
	}

}
