package com.speclint.review;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** The quality rules, using the draft definitions from the PRD. Any change here needs a new version. */
enum Rule {

	SPEC_001("Missing business value", Severity.LOW, true,
			"The story describes a user or business need; not a purely technical task",
			"It says who benefits and why",
			"The benefit is missing or only repeats the feature",
			"\"...so that I can send monthly totals to accounting\"",
			"\"As a user, I want an export button\""),

	SPEC_002("Ambiguous language", Severity.MEDIUM, false,
			"Always, for analyzable requirements",
			"Terms that affect behaviour have one reasonable meaning",
			"A term that affects behaviour has several reasonable meanings",
			"\"Show orders from the last 30 days\"",
			"\"Show recent orders\""),

	SPEC_003("Multiple responsibilities", Severity.LOW, false,
			"Always, for analyzable requirements",
			"It describes one deliverable capability",
			"It combines capabilities that could be delivered separately",
			"\"Reset a password using an email link\"",
			"\"Register, manage invoices and export reports\""),

	SPEC_004("Missing acceptance criteria", Severity.HIGH, false,
			"Always, for analyzable requirements",
			"Criteria cover the story's main behaviour",
			"There are no criteria, or main behaviour is not covered",
			"Every stated behaviour has a criterion",
			"Only an \"As a... I want...\" sentence"),

	SPEC_005("Untestable requirements", Severity.HIGH, true,
			"At least one acceptance criterion exists",
			"Every criterion has an observable result",
			"A criterion can't be objectively checked",
			"\"Results appear within 2 seconds\"",
			"\"The page is user-friendly\""),

	SPEC_006("Logical contradictions", Severity.HIGH, false,
			"Always, for analyzable requirements",
			"All statements can be true together",
			"Two statements can't both be true",
			"\"Email is required and must be confirmed\"",
			"\"Email is optional\" and \"every user must confirm their email\""),

	SPEC_007("Missing negative scenarios", Severity.MEDIUM, true,
			"The behaviour can be refused or follow an unwanted path",
			"At least the main unwanted paths are described",
			"A main unwanted path is missing",
			"\"If funds are insufficient, the transfer is refused\"",
			"A transfer story with only the successful path"),

	SPEC_008("Missing boundary conditions", Severity.LOW, true,
			"The story involves amounts, lengths, dates or ranges",
			"Relevant limits are stated",
			"A relevant limit is missing or unclear",
			"\"Password has 8 to 64 characters\"",
			"\"Password must be long enough\""),

	SPEC_009("Missing validation rules", Severity.MEDIUM, true,
			"The user or another system supplies data",
			"It says which data is valid",
			"Validity rules are missing",
			"\"Tax number has exactly 10 digits\"",
			"\"User enters a tax number\""),

	SPEC_010("Undefined error handling", Severity.MEDIUM, true,
			"The story has a meaningful business or user-facing failure scenario that requires explicitly defined "
					+ "behaviour; not every possible technical failure",
			"It defines the behaviour for that failure",
			"The behaviour for that failure is missing or undefined",
			"\"If payment times out, the order stays unpaid and the user is told\"",
			"\"The payment is sent to the provider\"");

	static final String RULE_SET_VERSION = "1-draft";

	/** For one underlying problem, the first matching rule wins. The rules not listed are evaluated independently. */
	static final List<Rule> PRECEDENCE = List.of(SPEC_006, SPEC_008, SPEC_009, SPEC_010, SPEC_007, SPEC_005, SPEC_002,
			SPEC_004);

	private final String title;

	private final Severity severity;

	private final boolean canBeNotApplicable;

	private final String appliesWhen;

	private final String passesWhen;

	private final String failsWhen;

	private final String passingExample;

	private final String failingExample;

	Rule(String title, Severity severity, boolean canBeNotApplicable, String appliesWhen, String passesWhen,
			String failsWhen, String passingExample, String failingExample) {
		this.title = title;
		this.severity = severity;
		this.canBeNotApplicable = canBeNotApplicable;
		this.appliesWhen = appliesWhen;
		this.passesWhen = passesWhen;
		this.failsWhen = failsWhen;
		this.passingExample = passingExample;
		this.failingExample = failingExample;
	}

	static Optional<Rule> fromId(String id) {
		return Stream.of(values()).filter(rule -> rule.id().equals(id)).findFirst();
	}

	/** The public identifier, such as SPEC-001. */
	String id() {
		return name().replace('_', '-');
	}

	String title() {
		return this.title;
	}

	Severity severity() {
		return this.severity;
	}

	boolean canBeNotApplicable() {
		return this.canBeNotApplicable;
	}

	String appliesWhen() {
		return this.appliesWhen;
	}

	String passesWhen() {
		return this.passesWhen;
	}

	String failsWhen() {
		return this.failsWhen;
	}

	String passingExample() {
		return this.passingExample;
	}

	String failingExample() {
		return this.failingExample;
	}

}
