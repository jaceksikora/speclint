package com.speclint.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.speclint.review.AnalysisOutcome.Evaluated;
import com.speclint.review.AnalysisOutcome.Finding;
import com.speclint.review.AnalysisOutcome.NotARequirement;
import com.speclint.review.InvalidAnalysisException.Reason;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class AnalysisParserTests {

	private static final String PASSED = "{\"findings\": [], \"status\": \"PASSED\"}";

	private static final String FINDING = "{\"explanation\": \"A problem.\", \"recommendation\": \"A fix.\", \"done\": true}";

	private static final String FAILED = evaluation("FAILED", FINDING);

	@Test
	void acceptsACompleteAnalysis() {
		AnalysisOutcome outcome = AnalysisParser.parse(analysisWith(Rule.SPEC_002, evaluation("FAILED", FINDING + "," + FINDING)));

		assertThat(outcome).isInstanceOfSatisfying(Evaluated.class, analysis -> {
			assertThat(analysis.evaluations()).containsOnlyKeys(Rule.values());
			assertThat(analysis.evaluations().get(Rule.SPEC_001).status()).isEqualTo(RuleStatus.PASSED);
			assertThat(analysis.evaluations().get(Rule.SPEC_002).status()).isEqualTo(RuleStatus.FAILED);
			assertThat(analysis.evaluations().get(Rule.SPEC_002).findings())
				.containsExactly(new Finding("A problem.", "A fix."), new Finding("A problem.", "A fix."));
		});
	}

	@ParameterizedTest
	@ValueSource(strings = { "not_applicable", "Not_Applicable", "NOT_APPLICABLE" })
	void acceptsAStatusInAnyCase(String status) {
		AnalysisOutcome outcome = AnalysisParser.parse(analysisWith(Rule.SPEC_005, evaluation(status, "")));

		assertThat(outcome).isInstanceOfSatisfying(Evaluated.class,
				analysis -> assertThat(analysis.evaluations().get(Rule.SPEC_005).status())
					.isEqualTo(RuleStatus.NOT_APPLICABLE));
	}

	@Test
	void keepsTextThatIsNotARequirementSeparate() {
		assertThat(AnalysisParser.parse(notARequirement("\"This is a recipe.\"", "null")))
			.isEqualTo(new NotARequirement("This is a recipe."));
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "MARKER", "{\"analyzable\": true, \"MARKER", "{\"analyzable\": false} MARKER" })
	void rejectsMalformedJson(String response) {
		assertRejected(response, Reason.MALFORMED_JSON);
	}

	@Test
	void rejectsJsonWithTheWrongStructure() {
		assertRejected("[]", Reason.WRONG_STRUCTURE);
		assertRejected("{\"rejectionReason\": null, \"evaluations\": null}", Reason.WRONG_STRUCTURE);
		assertRejected(analysis("[]"), Reason.WRONG_STRUCTURE);
		assertRejected(analysisWith(Rule.SPEC_001, "\"PASSED\""), Reason.WRONG_STRUCTURE);
		assertRejected(analysisWith(Rule.SPEC_001, "{\"status\": \"PASSED\"}"), Reason.WRONG_STRUCTURE);
	}

	@Test
	void rejectsADuplicateRule() {
		assertRejected(analysis("{" + allRulesPassed() + ", \"SPEC-001\": " + FAILED + "}"), Reason.DUPLICATE_FIELD);
	}

	@Test
	void rejectsAMissingRule() {
		assertRejected(analysis("{\"SPEC-001\": " + PASSED + "}"), Reason.MISSING_RULE);
	}

	@ParameterizedTest
	@ValueSource(strings = { "SPEC-011", "SPEC_001", "spec-001", "MARKER" })
	void rejectsAnUnknownRule(String id) {
		assertRejected(analysis("{" + allRulesPassed() + ", \"" + id + "\": " + PASSED + "}"), Reason.UNKNOWN_RULE);
	}

	@ParameterizedTest
	@ValueSource(strings = { "score", "severity", "MARKER" })
	void rejectsAnUnknownFieldAtEveryLevel(String field) {
		String extra = ", \"" + field + "\": 100}";

		assertRejected(withExtra(analysisWith(Rule.SPEC_001, PASSED), extra), Reason.UNKNOWN_FIELD);
		assertRejected(analysisWith(Rule.SPEC_001, withExtra(PASSED, extra)), Reason.UNKNOWN_FIELD);
		assertRejected(analysisWith(Rule.SPEC_001, evaluation("FAILED", withExtra(FINDING, extra))),
				Reason.UNKNOWN_FIELD);
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "PASS", "N/A", "MARKER" })
	void rejectsAnInvalidStatus(String status) {
		assertRejected(analysisWith(Rule.SPEC_001, evaluation(status, "")), Reason.INVALID_STATUS);
	}

	@Test
	void rejectsAMissingStatus() {
		assertRejected(analysisWith(Rule.SPEC_001, "{\"findings\": []}"), Reason.INVALID_STATUS);
	}

	@Test
	void rejectsAFailedRuleWithoutFindings() {
		assertRejected(analysisWith(Rule.SPEC_001, evaluation("FAILED", "")), Reason.FAILED_WITHOUT_FINDINGS);
	}

	@ParameterizedTest
	@ValueSource(strings = { "PASSED", "NOT_APPLICABLE" })
	void rejectsFindingsOnARuleThatDidNotFail(String status) {
		assertRejected(analysisWith(Rule.SPEC_001, evaluation(status, FINDING)), Reason.UNEXPECTED_FINDINGS);
	}

	@ParameterizedTest
	@EnumSource(names = { "SPEC_002", "SPEC_003", "SPEC_004", "SPEC_006" })
	void rejectsNotApplicableForARuleThatAlwaysApplies(Rule rule) {
		assertRejected(analysisWith(rule, evaluation("NOT_APPLICABLE", "")), Reason.RULE_ALWAYS_APPLIES);
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"explanation\": \" \", \"recommendation\": \"MARKER\"}",
			"{\"explanation\": \"MARKER\", \"recommendation\": \"\"}", "{\"explanation\": \"MARKER\"}",
			"{\"explanation\": 5, \"recommendation\": \"MARKER\"}" })
	void rejectsAFindingWithoutText(String finding) {
		assertRejected(analysisWith(Rule.SPEC_001, evaluation("FAILED", finding)), Reason.BLANK_TEXT);
	}

	@Test
	void removesNullCharactersFromText() {
		String finding = "{\"explanation\": \"A \\u0000problem.\", \"recommendation\": \"\\u0000A fix.\"}";

		assertThat(AnalysisParser.parse(analysisWith(Rule.SPEC_001, evaluation("FAILED", finding))))
			.isInstanceOfSatisfying(Evaluated.class,
					analysis -> assertThat(analysis.evaluations().get(Rule.SPEC_001).findings())
						.containsExactly(new Finding("A problem.", "A fix.")));
	}

	@Test
	void rejectsTextWithOnlyNullCharacters() {
		String finding = "{\"explanation\": \"\\u0000\", \"recommendation\": \"MARKER\"}";

		assertRejected(analysisWith(Rule.SPEC_001, evaluation("FAILED", finding)), Reason.BLANK_TEXT);
	}

	@ParameterizedTest
	@ValueSource(strings = { "null", "\"\"", "\"  \"" })
	void rejectsABlankRejectionReason(String reason) {
		assertRejected(notARequirement(reason, "null"), Reason.BLANK_TEXT);
	}

	@Test
	void rejectsEvaluationsThatContradictTheOutcome() {
		assertRejected(notARequirement("\"MARKER\"", "{" + allRulesPassed() + "}"), Reason.UNEXPECTED_EVALUATIONS);
		assertRejected(analysis("null"), Reason.MISSING_EVALUATIONS);
		assertRejected("{\"analyzable\": true, \"rejectionReason\": null}", Reason.MISSING_EVALUATIONS);
	}

	@ParameterizedTest
	@ValueSource(strings = { "\"MARKER\"", "\"\"", "5", "false", "{\"MARKER\": 1}", "[]" })
	void rejectsARejectionReasonOnAnAnalyzableStory(String reason) {
		assertRejected(completeAnalysis().replace("\"rejectionReason\": null", "\"rejectionReason\": " + reason),
				Reason.INVALID_REJECTION_REASON);
	}

	@Test
	void rejectsAnAnalyzableStoryWithoutTheRejectionReasonField() {
		assertRejected(completeAnalysis().replace("\"rejectionReason\": null, ", ""), Reason.INVALID_REJECTION_REASON);
	}

	@Test
	void rejectsANonAnalyzableTextWithoutTheEvaluationsField() {
		assertRejected("{\"analyzable\": false, \"rejectionReason\": \"MARKER\"}", Reason.MISSING_EVALUATIONS);
	}

	/** Also checks that nothing from the response can reach a log through the exception. */
	private static void assertRejected(String response, Reason reason) {
		InvalidAnalysisException thrown = catchThrowableOfType(InvalidAnalysisException.class,
				() -> AnalysisParser.parse(response));

		assertThat(thrown).isNotNull();
		assertThat(thrown.reason()).isEqualTo(reason);
		assertThat(thrown).hasMessage(reason.name()).hasNoCause();
		assertThat(thrown.getSuppressed()).isEmpty();
	}

	private static String analysisWith(Rule changed, String evaluation) {
		return analysis(Stream.of(Rule.values())
			.map(rule -> "\"" + rule.id() + "\": " + (rule == changed ? evaluation : PASSED))
			.collect(Collectors.joining(", ", "{", "}")));
	}

	private static String completeAnalysis() {
		return analysis("{" + allRulesPassed() + "}");
	}

	private static String allRulesPassed() {
		return Stream.of(Rule.values())
			.map(rule -> "\"" + rule.id() + "\": " + PASSED)
			.collect(Collectors.joining(", "));
	}

	private static String analysis(String evaluations) {
		return "{\"analyzable\": true, \"rejectionReason\": null, \"evaluations\": " + evaluations + "}";
	}

	private static String notARequirement(String reason, String evaluations) {
		return "{\"analyzable\": false, \"rejectionReason\": " + reason + ", \"evaluations\": " + evaluations + "}";
	}

	private static String evaluation(String status, String findings) {
		return "{\"findings\": [" + findings + "], \"status\": \"" + status + "\"}";
	}

	private static String withExtra(String object, String extra) {
		return object.substring(0, object.length() - 1) + extra;
	}

}
