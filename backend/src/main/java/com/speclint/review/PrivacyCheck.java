package com.speclint.review;

import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Decides whether the AI's text may be saved. It never returns or logs the text that it found. */
final class PrivacyCheck {

	enum Result {

		CLEAR, COPIED_TEXT, PERSONAL_DATA

	}

	private static final int COPIED_WORDS = 8;

	private static final int QUOTED_WORDS = 4;

	private static final int MIN_PHONE_DIGITS = 9;

	private static final int MAX_PHONE_DIGITS = 15;

	/** An apostrophe inside a word belongs to it. A hyphen splits it. */
	private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}\\p{N}]++(?:'[\\p{L}\\p{M}\\p{N}]++)*+");

	/** A double quote after a digit is a sign for inches, unless a quotation is already open. */
	private static final Pattern DOUBLE_QUOTED = Pattern.compile("(?<!\\p{N})\"([^\"]*+)\"");

	/** Not the end of a quotation, such as the last quote in 'Stop!', */
	private static final Pattern SINGLE_OPENING = Pattern
		.compile("(?<![\\p{L}\\p{M}\\p{N}])'(?=\\.{3}|[^\\s.,;:!?)\\]])");

	private static final Pattern SINGLE_CLOSING = Pattern.compile("(?<=\\S)'(?![\\p{L}\\p{N}])");

	/** One character before the @ is enough to recognize an address. */
	private static final Pattern EMAIL = Pattern
		.compile("[\\p{L}\\p{N}._%+-]@(?:[\\p{L}\\p{N}-]{1,63}\\.){1,9}\\p{L}{2,}");

	private static final Pattern ISO_DATE = Pattern
		.compile("(?<!\\d)(?<!\\d-)\\d{4}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\\d|3[01])"
				+ "(?:[Tt ]\\d{2}:\\d{2}(?::\\d{2}(?:[.,]\\d{1,9})?)?(?:[Zz]|[+-]\\d{2}:?\\d{2})?)?(?![.-]?\\d)");

	/** Digits joined by one space, hyphen or dot, or by a bracket with at most one of these on each side. */
	private static final Pattern DIGITS = Pattern.compile("\\d(?:(?:[ .-]?[()][ .-]?|[ .-])?\\d)*+");

	private PrivacyCheck() {
	}

	static Result check(String story, ScoredReview review) {
		List<String> storyWords = words(normalize(story));
		Set<List<String>> copied = runs(storyWords, COPIED_WORDS);
		Set<List<String>> quoted = runs(storyWords, QUOTED_WORDS);
		List<String> fields = review.rules()
			.stream()
			.flatMap(rule -> rule.findings().stream())
			.flatMap(finding -> Stream.of(finding.explanation(), finding.recommendation()))
			.map(PrivacyCheck::normalize)
			.toList();
		if (fields.stream().anyMatch(field -> copies(field, COPIED_WORDS, copied)
				|| quotations(field).stream().anyMatch(passage -> copies(passage, QUOTED_WORDS, quoted)))) {
			return Result.COPIED_TEXT;
		}
		if (fields.stream().anyMatch(field -> EMAIL.matcher(field).find() || hasPhoneNumber(field))) {
			return Result.PERSONAL_DATA;
		}
		return Result.CLEAR;
	}

	/**
	 * Gives characters that only look different, such as curly quotes and long dashes, one form. Removes
	 * invisible ones, such as soft hyphens, which would split a word.
	 */
	private static String normalize(String text) {
		return Normalizer.normalize(text, Form.NFKC)
			.replaceAll("\\p{Cf}", "")
			.replaceAll("[\u2018\u2019\u201A\u201B]", "'")
			.replaceAll("[\u201C\u201D\u201E\u201F\u00AB\u00BB`]", "\"")
			.replaceAll("\\p{Pd}", "-");
	}

	private static List<String> words(String text) {
		return WORD.matcher(text)
			.results()
			.map(word -> word.group().replace("'", "").toLowerCase(Locale.ROOT))
			.toList();
	}

	private static Set<List<String>> runs(List<String> words, int length) {
		Set<List<String>> runs = new HashSet<>();
		for (int start = 0; start + length <= words.size(); start++) {
			runs.add(words.subList(start, start + length));
		}
		return runs;
	}

	private static boolean copies(String text, int length, Set<List<String>> storyRuns) {
		return runs(words(text), length).stream().anyMatch(storyRuns::contains);
	}

	private static List<String> quotations(String text) {
		List<String> passages = new ArrayList<>();
		DOUBLE_QUOTED.matcher(text).results().forEach(quotation -> passages.add(quotation.group(1)));
		List<MatchResult> openings = SINGLE_OPENING.matcher(text).results().toList();
		for (int i = 0; i < openings.size(); i++) {
			int end = i + 1 < openings.size() ? openings.get(i + 1).start() : text.length();
			String rest = text.substring(openings.get(i).end(), end);
			// The last possible end, because an earlier one can be a plural, as in 'the users' orders'.
			SINGLE_CLOSING.matcher(rest)
				.results()
				.reduce((first, second) -> second)
				.ifPresent(closing -> passages.add(rest.substring(0, closing.start())));
		}
		return passages;
	}

	private static boolean hasPhoneNumber(String text) {
		// The replacement can't join the digits on either side of the date.
		String withoutDates = ISO_DATE.matcher(text).replaceAll("|");
		return DIGITS.matcher(withoutDates)
			.results()
			.map(MatchResult::group)
			// The parts catch two numbers in a row, which are too long together.
			.flatMap(number -> Stream.concat(Stream.of(number.replaceAll("\\D", "")), Stream.of(number.split("\\D+"))))
			.anyMatch(digits -> digits.length() >= MIN_PHONE_DIGITS && digits.length() <= MAX_PHONE_DIGITS);
	}

}
