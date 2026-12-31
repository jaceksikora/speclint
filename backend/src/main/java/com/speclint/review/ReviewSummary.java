package com.speclint.review;

import java.time.Instant;
import java.util.UUID;

/** One saved review in the user's list. */
record ReviewSummary(UUID id, Instant createdAt, int score, ReviewStatus status) {
}
