package com.speclint.review;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.speclint.review.AnalysisOutcome.Finding;

/** A review as it was stored. Severities and penalties are the saved ones, which may differ from today's rules. */
record SavedReview(UUID id, ReviewStatus status, Instant createdAt, int score, List<SavedRuleResult> rules,
		ReviewDraft.Versions versions) {

	record SavedRuleResult(String ruleId, String ruleTitle, Severity severity, RuleStatus status, int penalty,
			List<Finding> findings) {
	}

}
