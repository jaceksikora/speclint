package com.speclint.review;

import java.util.Comparator;
import java.util.List;

import com.speclint.review.ReviewDraft.Versions;
import com.speclint.review.SavedReview.SavedRuleResult;

/** The score and findings as the page shows them, for a new result and for a saved one. */
record ResultResponse(int score, int totalFindings, int applicableRules, List<FindingResponse> findings,
		List<RuleResponse> rules, Versions versions) {

	record FindingResponse(String ruleId, String ruleTitle, Severity severity, String explanation,
			String recommendation) {
	}

	record RuleResponse(String ruleId, String ruleTitle, Severity severity, RuleStatus status, int penalty,
			int findingCount) {
	}

	static ResultResponse of(ScoredReview review, Versions versions) {
		return of(review.score(), review.rules()
			.stream()
			.map(result -> new SavedRuleResult(result.rule().id(), result.rule().title(), result.rule().severity(),
					result.status(), result.penalty(), result.findings()))
			.toList(), versions);
	}

	/** Uses the stored severities and penalties, not today's. */
	static ResultResponse of(SavedReview review) {
		return of(review.score(), review.rules(), review.versions());
	}

	private static ResultResponse of(int score, List<SavedRuleResult> rules, Versions versions) {
		List<FindingResponse> findings = findings(rules);
		int applicable = (int) rules.stream().filter(rule -> rule.status() != RuleStatus.NOT_APPLICABLE).count();
		return new ResultResponse(score, findings.size(), applicable, findings,
				rules.stream().map(ResultResponse::rule).toList(), versions);
	}

	/** Most severe first. The rules already come in ID order, and the sort keeps that order within a severity. */
	private static List<FindingResponse> findings(List<SavedRuleResult> rules) {
		return rules.stream()
			.sorted(Comparator.comparing(SavedRuleResult::severity))
			.flatMap(rule -> rule.findings()
				.stream()
				.map(finding -> new FindingResponse(rule.ruleId(), rule.ruleTitle(), rule.severity(),
						finding.explanation(), finding.recommendation())))
			.toList();
	}

	private static RuleResponse rule(SavedRuleResult rule) {
		return new RuleResponse(rule.ruleId(), rule.ruleTitle(), rule.severity(), rule.status(), rule.penalty(),
				rule.findings().size());
	}

}
