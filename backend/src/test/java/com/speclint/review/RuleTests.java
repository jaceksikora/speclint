package com.speclint.review;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

class RuleTests {

	@Test
	void hasTheTenRulesFromThePrd() {
		assertThat(Rule.values()).extracting(Rule::id)
			.containsExactly("SPEC-001", "SPEC-002", "SPEC-003", "SPEC-004", "SPEC-005", "SPEC-006", "SPEC-007",
					"SPEC-008", "SPEC-009", "SPEC-010");
	}

	@Test
	void usesTheSeveritiesFromThePrd() {
		assertThat(rulesWith(Severity.HIGH)).containsExactly("SPEC-004", "SPEC-005", "SPEC-006");
		assertThat(rulesWith(Severity.MEDIUM)).containsExactly("SPEC-002", "SPEC-007", "SPEC-009", "SPEC-010");
		assertThat(rulesWith(Severity.LOW)).containsExactly("SPEC-001", "SPEC-003", "SPEC-008");
		assertThat(Stream.of(Severity.values()).map(Severity::points)).containsExactly(15, 10, 5);
	}

	@Test
	void allPointsAddUpToOneHundred() {
		assertThat(Stream.of(Rule.values()).mapToInt(rule -> rule.severity().points()).sum()).isEqualTo(100);
	}

	@Test
	void fourRulesAlwaysApply() {
		assertThat(Stream.of(Rule.values()).filter(rule -> !rule.canBeNotApplicable()).map(Rule::id))
			.containsExactly("SPEC-002", "SPEC-003", "SPEC-004", "SPEC-006");
	}

	@Test
	void followsThePrecedenceFromThePrd() {
		assertThat(Rule.PRECEDENCE).extracting(Rule::id)
			.containsExactly("SPEC-006", "SPEC-008", "SPEC-009", "SPEC-010", "SPEC-007", "SPEC-005", "SPEC-002",
					"SPEC-004");
	}

	private static Stream<String> rulesWith(Severity severity) {
		return Stream.of(Rule.values()).filter(rule -> rule.severity() == severity).map(Rule::id);
	}

}
