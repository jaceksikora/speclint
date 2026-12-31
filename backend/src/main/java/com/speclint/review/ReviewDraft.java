package com.speclint.review;

import java.time.Instant;
import java.util.UUID;

/** Everything needed to save a review that passed the privacy check. It deliberately has no field for the story. */
record ReviewDraft(UUID reviewId, long accountId, Instant createdAt, ScoredReview review, Versions versions) {

	/** What produced the result. Results are comparable only if all four are the same. */
	record Versions(String model, String prompt, String ruleSet, String scoring) {
	}

}
