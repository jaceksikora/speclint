package com.speclint.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

import com.speclint.review.AnalysisOutcome.Evaluated;
import com.speclint.review.AnalysisOutcome.Evaluation;
import com.speclint.review.AnalysisOutcome.Finding;
import com.speclint.review.ScoredReview.RuleResult;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ScorerTests {

	private final Map<Rule, Evaluation> evaluations = new EnumMap<>(Rule.class);

	ScorerTests() {
		for (Rule rule : Rule.values()) {
			set(rule, RuleStatus.PASSED, 0);
		}
	}

	@Test
	void scoresOneHundredWhenEveryRulePasses() {
		ScoredReview review = score();

		assertThat(review.score()).isEqualTo(100);
		assertThat(review.totalFindings()).isZero();
		assertThat(review.applicableRules()).isEqualTo(10);
		assertThat(review.rules()).extracting(RuleResult::rule).containsExactly(Rule.values());
	}

	@Test
	void scoresZeroWhenEveryRuleFails() {
		for (Rule rule : Rule.values()) {
			set(rule, RuleStatus.FAILED, 1);
		}

		assertThat(score().score()).isZero();
		assertThat(score().totalFindings()).isEqualTo(10);
	}

	@ParameterizedTest
	@CsvSource({ "SPEC-001, 5", "SPEC-002, 10", "SPEC-003, 5", "SPEC-004, 15", "SPEC-005, 15", "SPEC-006, 15",
			"SPEC-007, 10", "SPEC-008, 5", "SPEC-009, 10", "SPEC-010, 10" })
	void subtractsThePointsOfTheFailedRule(String id, int points) {
		Rule failed = Rule.fromId(id).orElseThrow();
		set(failed, RuleStatus.FAILED, 1);

		ScoredReview review = score();

		assertThat(review.score()).isEqualTo(100 - points);
		assertThat(review.rules())
			.allSatisfy(result -> assertThat(result.penalty()).isEqualTo(result.rule() == failed ? points : 0));
	}

	@Test
	void subtractsARuleOnceHoweverManyFindingsItHas() {
		set(Rule.SPEC_002, RuleStatus.FAILED, 3);

		assertThat(score().score()).isEqualTo(90);
		assertThat(score().totalFindings()).isEqualTo(3);
	}

	@Test
	void subtractsNothingForRulesThatAreNotApplicable() {
		set(Rule.SPEC_005, RuleStatus.NOT_APPLICABLE, 0);
		set(Rule.SPEC_008, RuleStatus.NOT_APPLICABLE, 0);

		assertThat(score().score()).isEqualTo(100);
		assertThat(score().applicableRules()).isEqualTo(8);
	}

	@Test
	void neverScoresAnIncompleteAnalysis() {
		this.evaluations.remove(Rule.SPEC_010);

		assertThatIllegalArgumentException().isThrownBy(this::score);
	}

	private ScoredReview score() {
		return Scorer.score(new Evaluated(this.evaluations));
	}

	private void set(Rule rule, RuleStatus status, int findings) {
		this.evaluations.put(rule,
				new Evaluation(status, Collections.nCopies(findings, new Finding("A problem.", "A fix."))));
	}

}
