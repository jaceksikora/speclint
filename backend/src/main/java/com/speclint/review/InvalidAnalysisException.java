package com.speclint.review;

/** The AI response broke a validation rule. Carries only a fixed reason, because the response can repeat the story. */
class InvalidAnalysisException extends RuntimeException {

	enum Reason {

		MALFORMED_JSON, DUPLICATE_FIELD, UNKNOWN_FIELD, WRONG_STRUCTURE, MISSING_RULE, UNKNOWN_RULE, INVALID_STATUS,
		FAILED_WITHOUT_FINDINGS, UNEXPECTED_FINDINGS, RULE_ALWAYS_APPLIES, BLANK_TEXT, UNEXPECTED_EVALUATIONS,
		MISSING_EVALUATIONS, INVALID_REJECTION_REASON

	}

	private final Reason reason;

	InvalidAnalysisException(Reason reason) {
		super(reason.name());
		this.reason = reason;
	}

	Reason reason() {
		return this.reason;
	}

}
