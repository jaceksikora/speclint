package com.speclint.review;

import java.util.List;

import com.speclint.review.AnalysisOutcome.Finding;

/** The score of one complete analysis, with the figures shown beside it. */
record ScoredReview(int score, int totalFindings, int applicableRules, List<RuleResult> rules) {

	/** One row of the score breakdown. */
	record RuleResult(Rule rule, RuleStatus status, int penalty, List<Finding> findings) {
	}

}
