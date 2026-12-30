package com.speclint.review;

import java.util.Comparator;
import java.util.List;

import com.speclint.review.ReviewService.CompletedReview;
import com.speclint.review.ScoredReview.RuleResult;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ReviewController {

	private final ReviewService reviews;

	ReviewController(ReviewService reviews) {
		this.reviews = reviews;
	}

	/** No validation annotations here: Spring would write a rejected story to the log. */
	record AnalysisRequest(String story, Long expectedAccountId) {

		@Override
		public String toString() {
			return "AnalysisRequest[story hidden]";
		}

	}

	record AnalysisResponse(int score, int totalFindings, int applicableRules, List<FindingResponse> findings,
			List<RuleResponse> rules, Versions versions) {
	}

	record FindingResponse(String ruleId, String ruleTitle, Severity severity, String explanation,
			String recommendation) {
	}

	record RuleResponse(String ruleId, String ruleTitle, Severity severity, RuleStatus status, int penalty,
			int findingCount) {
	}

	/** Results are comparable only if all four are the same. */
	record Versions(String model, String prompt, String ruleSet, String scoring) {
	}

	@PostMapping("/api/analyses")
	AnalysisResponse analyze(@AuthenticationPrincipal OidcUser user, @RequestBody AnalysisRequest request) {
		CompletedReview completed = this.reviews.review(user.getSubject(), request.expectedAccountId(),
				request.story());
		ScoredReview review = completed.review();
		return new AnalysisResponse(review.score(), review.totalFindings(), review.applicableRules(),
				findings(review.rules()), review.rules().stream().map(ReviewController::rule).toList(),
				new Versions(completed.model(), AnalysisPrompt.PROMPT_VERSION, Rule.RULE_SET_VERSION,
						Scorer.SCORING_VERSION));
	}

	/** Most severe first. The rules already come in ID order, and the sort keeps that order within a severity. */
	private static List<FindingResponse> findings(List<RuleResult> rules) {
		return rules.stream()
			.sorted(Comparator.comparing(result -> result.rule().severity()))
			.flatMap(result -> result.findings()
				.stream()
				.map(finding -> new FindingResponse(result.rule().id(), result.rule().title(),
						result.rule().severity(), finding.explanation(), finding.recommendation())))
			.toList();
	}

	private static RuleResponse rule(RuleResult result) {
		return new RuleResponse(result.rule().id(), result.rule().title(), result.rule().severity(), result.status(),
				result.penalty(), result.findings().size());
	}

}
