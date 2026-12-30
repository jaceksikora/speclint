package com.speclint.review;

import java.util.List;
import java.util.stream.Stream;

import com.speclint.review.AnalysisOutcome.Evaluated;
import com.speclint.review.AnalysisOutcome.Evaluation;
import com.speclint.review.ScoredReview.RuleResult;

/** Calculates the score. Each failed rule costs its points once, however many findings it has. */
final class Scorer {

	static final String SCORING_VERSION = "1";

	private static final int MAX_SCORE = 100;

	private Scorer() {
	}

	static ScoredReview score(Evaluated analysis) {
		List<RuleResult> rules = Stream.of(Rule.values())
			.map(rule -> result(rule, analysis.evaluations().get(rule)))
			.toList();
		int penalties = rules.stream().mapToInt(RuleResult::penalty).sum();
		int findings = rules.stream().mapToInt(result -> result.findings().size()).sum();
		int applicable = (int) rules.stream().filter(result -> result.status() != RuleStatus.NOT_APPLICABLE).count();
		return new ScoredReview(MAX_SCORE - penalties, findings, applicable, rules);
	}

	private static RuleResult result(Rule rule, Evaluation evaluation) {
		int penalty = evaluation.status() == RuleStatus.FAILED ? rule.severity().points() : 0;
		return new RuleResult(rule, evaluation.status(), penalty, evaluation.findings());
	}

}
