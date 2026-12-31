package com.speclint.review;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.speclint.review.AnalysisOutcome.Finding;
import com.speclint.review.PrivacyCheck.Result;
import com.speclint.review.ScoredReview.RuleResult;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The limits come from the PRD: 8 copied words, or 4 inside quotation marks. */
class PrivacyCheckTests {

	private static final String STORY = "As a clerk, I want to print monthly invoices for every regional office.";

	private static final String SAFE = "Say who benefits.";

	@Test
	void allowsTextInTheAisOwnWords() {
		assertThat(check("The benefit is missing, so the value is unclear.")).isEqualTo(Result.CLEAR);
	}

	@Test
	void allowsAReviewWithoutFindings() {
		assertThat(PrivacyCheck.check(STORY, review(List.of()))).isEqualTo(Result.CLEAR);
	}

	@Test
	void allowsSevenCopiedWordsAndBlocksEight() {
		assertThat(check("The text to print monthly invoices for every regional is unclear.")).isEqualTo(Result.CLEAR);
		assertThat(check("The text to print monthly invoices for every regional office is unclear."))
			.isEqualTo(Result.COPIED_TEXT);
	}

	@Test
	void allowsEightStoryWordsThatAreNotConsecutive() {
		assertThat(check("The text to print monthly invoices, but for every regional office, is unclear."))
			.isEqualTo(Result.CLEAR);
	}

	@ParameterizedTest
	@ValueSource(strings = { "TO PRINT MONTHLY INVOICES FOR EVERY REGIONAL OFFICE",
			"to print: monthly, invoices (for) every - regional... office!",
			"to  print\n\nmonthly\tinvoices for\u00A0every   regional office" })
	void ignoresCasePunctuationAndExtraSpaces(String copy) {
		assertThat(check(copy)).isEqualTo(Result.COPIED_TEXT);
	}

	/** Text pasted from Word or a web page often contains these, and nobody can see them. */
	@ParameterizedTest
	@ValueSource(strings = { "\u00AD", "\u200B", "\uFEFF" })
	void ignoresInvisibleCharacters(String invisible) {
		String copy = "to print monthly invoices for every regional office";
		String marked = "to print monthly invoi" + invisible + "ces for every regional office";

		assertThat(check(marked, copy)).isEqualTo(Result.COPIED_TEXT);
		assertThat(check(copy, marked)).isEqualTo(Result.COPIED_TEXT);
		assertThat(check(marked, "The phrase \"print monthly invoices for\" is unclear.")).isEqualTo(Result.COPIED_TEXT);
		assertThat(check("Write to jan" + invisible + "@example.com.")).isEqualTo(Result.PERSONAL_DATA);
		assertThat(check("Call 600" + invisible + "700" + invisible + "800.")).isEqualTo(Result.PERSONAL_DATA);
	}

	@ParameterizedTest
	@ValueSource(strings = { "\"%s\"", "'%s'", "\u201C%s\u201D", "\u2018%s\u2019", "\u201E%s\u201D", "\u00AB%s\u00BB",
			"`%s`" })
	void allowsThreeQuotedWordsAndBlocksFour(String quotation) {
		assertThat(check("The phrase " + quotation.formatted("print monthly invoices") + " is unclear."))
			.isEqualTo(Result.CLEAR);
		assertThat(check("The phrase " + quotation.formatted("print monthly invoices for") + " is unclear."))
			.isEqualTo(Result.COPIED_TEXT);
	}

	@ParameterizedTest
	@ValueSource(strings = { "The phrase \"must print monthly invoices for them\" is unclear.",
			"The phrase \"Print, MONTHLY  invoices - for\" is unclear.",
			"Both 'office' and 'print monthly invoices for' are unclear.",
			"A 5\" label and \"print monthly invoices for\" are unclear." })
	void findsAStoryPassageAnywhereInsideAQuotation(String text) {
		assertThat(check(text)).isEqualTo(Result.COPIED_TEXT);
	}

	@ParameterizedTest
	@ValueSource(strings = { "It should print monthly invoices for them.",
			"Terms like \"office\" print monthly invoices for \"clerk\".",
			"Terms like 'office' print monthly invoices for 'clerk'.",
			"The clerk's print monthly invoices for the users' needs." })
	void allowsFourStoryWordsOutsideAQuotation(String text) {
		assertThat(check(text)).isEqualTo(Result.CLEAR);
	}

	@Test
	void aPluralApostropheDoesNotEndAQuotation() {
		String story = "Show the users' orders today.";

		assertThat(check(story, "The phrase 'the users' orders today' is unclear.")).isEqualTo(Result.COPIED_TEXT);
	}

	@Test
	void countsAWordWithAnApostropheAsOne() {
		String story = "Clerks don't print any old monthly invoices here.";

		assertThat(check(story, "clerks don't print any old monthly invoices")).isEqualTo(Result.CLEAR);
		assertThat(check(story, "clerks don\u2019t print any old monthly invoices here")).isEqualTo(Result.COPIED_TEXT);
		assertThat(check(story, "The phrase 'clerks don't print' is unclear.")).isEqualTo(Result.CLEAR);
		assertThat(check(story, "The phrase 'clerks don't print any' is unclear.")).isEqualTo(Result.COPIED_TEXT);
	}

	@Test
	void countsAWordWithAHyphenAsTwo() {
		String story = "Send one e-mail to each new regional office.";

		assertThat(check(story, "send one e-mail to each new")).isEqualTo(Result.CLEAR);
		assertThat(check(story, "send one e-mail to each new regional")).isEqualTo(Result.COPIED_TEXT);
		assertThat(check(story, "The phrase \"one e-mail\" is unclear.")).isEqualTo(Result.CLEAR);
		assertThat(check(story, "The phrase \"one e-mail to\" is unclear.")).isEqualTo(Result.COPIED_TEXT);
	}

	@ParameterizedTest
	@ValueSource(strings = { "to print monthly invoices for every regional office", "Write to jan@example.com.",
			"Call 600 700 800." })
	void checksBothTextFieldsOfEveryFinding(String text) {
		Finding safe = new Finding(SAFE, SAFE);

		assertThat(PrivacyCheck.check(STORY, review(List.of(safe, new Finding(text, SAFE))))).isNotEqualTo(Result.CLEAR);
		assertThat(PrivacyCheck.check(STORY, review(List.of(safe, new Finding(SAFE, text))))).isNotEqualTo(Result.CLEAR);
	}

	@Test
	void doesNotJoinSeparateFields() {
		assertThat(PrivacyCheck.check(STORY,
				review(List.of(new Finding("to print monthly invoices", "for every regional office")))))
			.isEqualTo(Result.CLEAR);
	}

	@ParameterizedTest
	@ValueSource(strings = { "jan@example.com", "Jan.Kowalski+test@mail.example.co.uk", "<j_k@example.pl>",
			"za\u017C\u00F3\u0142\u0107@example.pl" })
	void blocksEmailAddresses(String email) {
		assertThat(check("Write to " + email + ".")).isEqualTo(Result.PERSONAL_DATA);
	}

	@ParameterizedTest
	@ValueSource(strings = { "600700800", "600 700 800", "600-700-800", "600.700.800", "(22) 123 45 67", "(22)1234567",
			"+48 600 700 800", "+48600700800", "+44 (0)20 7946 0958", "600\u00A0700\u00A0800", "600\u2013700\u2013800",
			"123456789012345", "600700800 600700801" })
	void blocksPhoneNumbers(String phone) {
		assertThat(check("Call " + phone + ".")).isEqualTo(Result.PERSONAL_DATA);
	}

	@ParameterizedTest
	@ValueSource(strings = { "12345678", "600 700 80", "1234567890123456", "1234 5678 9012 3456", "5,000", "100,000,000",
			"600,700,800", "600  700  800", "600 - 700 - 800", "600/700/800", "2026-12-31", "2026-12-31 14:30",
			"2026-12-31T14:30:00Z", "2026-12-31 14:30:15.123+01:00", "2026-12-31 100", "2026-12-31 2027-01-31",
			"31.12.2026", "SPEC-001", "user@home" })
	void allowsOrdinaryNumbersDatesAndText(String text) {
		assertThat(check("Use " + text + " as the limit.")).isEqualTo(Result.CLEAR);
	}

	@Test
	void stillFindsAPhoneNumberNextToADate() {
		assertThat(check("On 2026-12-31 14:30 call 600 700 800.")).isEqualTo(Result.PERSONAL_DATA);
	}

	@Test
	void handlesVeryLongText() {
		assertThat(check("a1' ".repeat(20_000) + "1".repeat(50_000))).isEqualTo(Result.CLEAR);
	}

	private static Result check(String text) {
		return check(STORY, text);
	}

	private static Result check(String story, String text) {
		return PrivacyCheck.check(story, review(List.of(new Finding(text, SAFE))));
	}

	private static ScoredReview review(List<Finding> findings) {
		return new ScoredReview(90, findings.size(), 10,
				List.of(new RuleResult(Rule.SPEC_001, RuleStatus.PASSED, 0, List.of()),
						new RuleResult(Rule.SPEC_002, RuleStatus.FAILED, 10, findings)));
	}

}
